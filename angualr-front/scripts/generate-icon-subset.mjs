import { readdir, readFile, writeFile } from 'node:fs/promises';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = fileURLToPath(new URL('../', import.meta.url));
const sourcePath = join(root, 'node_modules/bootstrap-icons/font/bootstrap-icons.css');
const source = await readFile(sourcePath, 'utf8');
const iconNames = new Set();

async function collect(path) {
  for (const entry of await readdir(path, { withFileTypes: true })) {
    if (entry.name === 'node_modules' || entry.name === 'dist' || entry.name.startsWith('.')) continue;
    const fullPath = join(path, entry.name);
    if (entry.isDirectory()) await collect(fullPath);
    else if (/\.(html|ts|css)$/.test(entry.name)) {
      const content = await readFile(fullPath, 'utf8');
      for (const match of content.matchAll(/\bbi-([a-z0-9-]+)\b/g)) iconNames.add(`bi-${match[1]}`);
    }
  }
}

await collect(join(root, 'src'));
const rules = new Map([...source.matchAll(/\.(bi-[a-z0-9-]+)::before\s*\{\s*content:\s*("[^"]+")\s*;\s*\}/g)]
  .map(match => [match[1], `.${match[1]}::before { content: ${match[2]}; }`]));
const missing = [...iconNames].filter(name => !rules.has(name));
if (missing.length) throw new Error(`Bootstrap Icons introuvables : ${missing.join(', ')}`);

const face = source.match(/@font-face\s*\{[\s\S]*?\n\}/)?.[0]?.replaceAll('./fonts/', '../node_modules/bootstrap-icons/font/fonts/');
const base = source.match(/\.bi::before,[\s\S]*?\n\}/)?.[0];
if (!face || !base) throw new Error('Bloc de police Bootstrap Icons introuvable');
const css = `/* Bootstrap Icons ${source.match(/Bootstrap Icons v([^ ]+)/)?.[1] ?? ''}; MIT License. Generated from icons used in src. */\n${face}\n${base}\n${[...iconNames].sort().map(name => rules.get(name)).join('\n')}\n`;
await writeFile(join(root, 'src/bootstrap-icons-subset.css'), css);
