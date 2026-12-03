import bcrypt from 'bcryptjs';
import readline from 'node:readline/promises';
import { stdin, stdout } from 'node:process';

const rl = readline.createInterface({ input: stdin, output: stdout });
const password = await rl.question('Enter a NEW strong NEXUS login password (input may be visible): ');
rl.close();
if (password.length < 12) {
  console.error('Use at least 12 characters. No hash generated.');
  process.exit(1);
}
console.log('\nAPP_LOGIN_PASSWORD_HASH=' + await bcrypt.hash(password, 12));
