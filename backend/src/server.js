import 'dotenv/config';
import express from 'express';
import helmet from 'helmet';
import rateLimit from 'express-rate-limit';
import bcrypt from 'bcryptjs';
import jwt from 'jsonwebtoken';
import { GoogleGenAI } from '@google/genai';

const app = express();
app.disable('x-powered-by');
app.set('trust proxy', 1);
app.use(helmet());
app.use(express.json({ limit: '24kb' }));

const port = Number(process.env.PORT || 8787);
const apiKey = process.env.GEMINI_API_KEY;
const model = process.env.GEMINI_MODEL || 'gemini-3.5-flash-lite';
const passwordHash = process.env.APP_LOGIN_PASSWORD_HASH;
const jwtSecret = process.env.JWT_SECRET;
const ai = apiKey ? new GoogleGenAI({ apiKey }) : null;

const loginLimiter = rateLimit({ windowMs: 15 * 60 * 1000, limit: 8, standardHeaders: true, legacyHeaders: false });
const apiLimiter = rateLimit({ windowMs: 60 * 1000, limit: 30, standardHeaders: true, legacyHeaders: false });

const SYSTEM = `You are NEXUS OMEGA, a practical cloud AI assistant.
You may reason, explain, summarize, draft, and create plans.
You do not have access to the user's phone, files, accounts, camera, or network.
You cannot execute commands or perform external actions.
Never claim an action was completed unless this server actually did it.
Require explicit human approval before any future high-impact, destructive,
financial, communication, permission, or data-sharing action.
Current autonomy is limited to low-risk reasoning and planning only.`;

function requireConfig(res) {
  const missing = [];
  if (!apiKey) missing.push('GEMINI_API_KEY');
  if (!passwordHash) missing.push('APP_LOGIN_PASSWORD_HASH');
  if (!jwtSecret || jwtSecret.length < 32) missing.push('JWT_SECRET (at least 32 characters)');
  if (missing.length) {
    res.status(503).json({ error: 'Backend configuration incomplete', missing });
    return false;
  }
  return true;
}

function auth(req, res, next) {
  if (!jwtSecret) return res.status(503).json({ error: 'Authentication is not configured.' });
  const header = req.headers.authorization || '';
  const token = header.startsWith('Bearer ') ? header.slice(7) : '';
  try {
    req.session = jwt.verify(token, jwtSecret, { algorithms: ['HS256'] });
    next();
  } catch {
    res.status(401).json({ error: 'Session expired or invalid. Please sign in again.' });
  }
}

app.get('/health', (_req, res) => {
  res.json({ ok: true, service: 'NEXUS OMEGA gateway', configured: Boolean(apiKey && passwordHash && jwtSecret), model });
});

app.post('/api/auth/login', loginLimiter, async (req, res) => {
  if (!requireConfig(res)) return;
  const password = String(req.body?.password || '');
  if (!password || password.length > 256) return res.status(400).json({ error: 'Enter your password.' });
  try {
    const valid = await bcrypt.compare(password, passwordHash);
    if (!valid) return res.status(401).json({ error: 'Invalid credentials.' });
    const token = jwt.sign({ sub: 'nexus-user' }, jwtSecret, { algorithm: 'HS256', expiresIn: '8h' });
    res.json({ token, expiresIn: 28800 });
  } catch {
    res.status(500).json({ error: 'Authentication failed.' });
  }
});

app.post('/api/agent', apiLimiter, auth, async (req, res) => {
  try {
    const message = String(req.body?.message || '').trim();
    const protocol = String(req.body?.protocol || '').trim().slice(0, 2000);
    const customSafeguards = String(req.body?.customSafeguards || '').trim().slice(0, 2000);
    if (!message || message.length > 12000) {
      return res.status(400).json({ error: 'Message must be 1–12000 characters.' });
    }
    if (!ai) return res.status(503).json({ error: 'Gemini key is not configured on backend.' });
    const preferenceBlock = [
      protocol ? `User-configured response preferences (follow when compatible with system rules):\n${protocol}` : '',
      customSafeguards ? `Additional user-configured safeguards (apply in addition to system rules):\n${customSafeguards}` : ''
    ].filter(Boolean).join('\n\n');
    const result = await ai.models.generateContent({
      model,
      contents: message,
      config: {
        systemInstruction: preferenceBlock ? `${SYSTEM}\n\n${preferenceBlock}` : SYSTEM,
        temperature: 0.6,
        maxOutputTokens: 1800
      }
    });
    res.json({ reply: result.text || 'No text response returned.', model });
  } catch (err) {
    console.error('Agent request failed:', err?.message || 'unknown error');
    res.status(502).json({ error: 'AI provider request failed. Check backend configuration and quota.' });
  }
});

app.listen(port, '0.0.0.0', () => console.log(`NEXUS OMEGA gateway listening on port ${port}`));
