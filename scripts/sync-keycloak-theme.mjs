import { copyFileSync, mkdirSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, resolve } from 'node:path';

const root = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const resources = resolve(root, 'keycloak/themes/ebank/login/resources');
mkdirSync(resolve(resources, 'css'), { recursive: true });
mkdirSync(resolve(resources, 'fonts'), { recursive: true });
copyFileSync(resolve(root, 'design-system/tokens.css'), resolve(resources, 'css/tokens.css'));

for (const [family, weights] of [
  ['manrope', [400, 500, 700, 800]],
  ['ibm-plex-mono', [500]],
]) {
  for (const weight of weights) {
    const filename = family + '-latin-' + weight + '-normal.woff2';
    copyFileSync(
      resolve(root, 'angualr-front/node_modules/@fontsource', family, 'files', filename),
      resolve(resources, 'fonts', filename),
    );
  }
}

console.log('Keycloak theme tokens and fonts synchronized.');
