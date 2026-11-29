// Gera a licença do Clove Chat Bubble para um servidor.
// Uso: node licenca.js "Nome do servidor"
// A chave privada fica em ../chaves/clovebubble-privada.pem e NUNCA vai para o GitHub nem para ninguém.
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');

const nome = (process.argv[2] || '').trim();
if (!nome || nome.includes(':')) {
  console.error('Uso: node licenca.js "Nome do servidor"  (sem dois-pontos no nome)');
  process.exit(1);
}
const chave = crypto.createPrivateKey(fs.readFileSync(path.join(__dirname, '..', 'chaves', 'clovebubble-privada.pem')));
const assinatura = crypto.sign(null, Buffer.from(`clovebubble|${nome}`, 'utf8'), chave).toString('base64');
console.log('Cole no config/clovebubble-server.toml do servidor:');
console.log(`licenca = "${nome}:${assinatura}"`);
