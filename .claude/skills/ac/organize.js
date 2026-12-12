#!/usr/bin/env node
// Sorts every category of an AranarthCore changelog into [+] then [~] then [-].
// The sort is stable: inside each group, entries keep their original top-to-bottom order.
// Usage: node .claude/skills/ac/organize.js [changelog file] [--check]
//   No file: uses the highest-versioned "changelog v.X.Y.txt" in src/main/resources/changelog
//   --check: prints what would change and exits 1 if the file is not organized, writes nothing
// Usage: node .claude/skills/ac/organize.js --next [version] [--no-plugin-yml]
//   Creates the next "changelog v.X.Y.txt" with the title and every category header of the latest file (no entries),
//   and sets "version:" in src/main/resources/plugin.yml to match. Version defaults to the latest one plus 1 in its
//   last part (1.18 - 1.19, 1.9 - 1.10). Refuses to overwrite an existing file

const fs = require('fs');
const path = require('path');

const ORDER = { '+': 0, '~': 1, '-': 2 };
const BULLET = /^\[([+~-])\]\s/;

function findLatestChangelog() {
    const dir = path.join(process.cwd(), 'src', 'main', 'resources', 'changelog');
    const files = fs.readdirSync(dir).filter((name) => /^changelog v\.\d+(\.\d+)*\.txt$/.test(name));
    if (files.length === 0) {
        throw new Error('No "changelog v.X.Y.txt" files in ' + dir);
    }
    const version = (name) => name.match(/v\.([\d.]+)\.txt$/)[1].split('.').map(Number);
    files.sort((a, b) => {
        const va = version(a);
        const vb = version(b);
        for (let i = 0; i < Math.max(va.length, vb.length); i++) {
            const diff = (va[i] || 0) - (vb[i] || 0);
            if (diff !== 0) {
                return diff;
            }
        }
        return 0;
    });
    return path.join(dir, files[files.length - 1]);
}

function organize(text) {
    const eol = text.includes('\r\n') ? '\r\n' : '\n';
    const endsWithNewline = /\r?\n$/.test(text);
    const lines = text.replace(/\r?\n$/, '').split(/\r?\n/);
    const output = [];
    const moved = [];
    let index = 0;

    while (index < lines.length) {
        if (!BULLET.test(lines[index])) {
            output.push(lines[index]);
            index++;
            continue;
        }

        // A run of consecutive bullets is one category. A non-bullet, non-blank line inside the run
        // (a wrapped continuation) stays attached to the bullet above it.
        const entries = [];
        while (index < lines.length && lines[index].trim() !== '' && (BULLET.test(lines[index]) || entries.length > 0)) {
            const match = lines[index].match(BULLET);
            if (match) {
                entries.push({ type: match[1], lines: [lines[index]], position: entries.length });
            } else {
                entries[entries.length - 1].lines.push(lines[index]);
            }
            index++;
        }

        const sorted = [...entries].sort((a, b) => ORDER[a.type] - ORDER[b.type] || a.position - b.position);
        sorted.forEach((entry, newPosition) => {
            if (entry.position !== newPosition) {
                moved.push(entry.lines[0]);
            }
            output.push(...entry.lines);
        });
    }

    return { text: output.join(eol) + (endsWithNewline ? eol : ''), moved };
}

function createNext(versionArg, updatePluginYml) {
    const latest = findLatestChangelog();
    const latestVersion = latest.match(/v\.([\d.]+)\.txt$/)[1];
    const parts = latestVersion.split('.').map(Number);
    parts[parts.length - 1]++;
    const nextVersion = versionArg || parts.join('.');
    if (!/^\d+(\.\d+)+$/.test(nextVersion)) {
        throw new Error('Not a version: ' + nextVersion);
    }

    const target = path.join(path.dirname(latest), 'changelog v.' + nextVersion + '.txt');
    if (fs.existsSync(target)) {
        throw new Error(path.basename(target) + ' already exists');
    }

    // A header is any non-blank line after the title that follows a blank line and is not an entry
    const lines = fs.readFileSync(latest, 'utf8').split(/\r?\n/);
    const headers = lines.filter((line, index) => index > 0 && line.trim() !== '' && lines[index - 1].trim() === ''
            && !BULLET.test(line) && !line.startsWith('- '));
    if (headers.length === 0) {
        throw new Error('No category headers found in ' + path.basename(latest));
    }

    // Same shape as the hand-made files: title, then each header separated by a blank line, no trailing newline
    fs.writeFileSync(target, ['AranarthCore v. ' + nextVersion, ...headers].join('\n\n'), 'utf8');
    console.log('Created ' + path.basename(target) + ' with ' + headers.length + ' categories: ' + headers.join('; '));

    if (!updatePluginYml) {
        return;
    }
    const pluginYml = path.join(process.cwd(), 'src', 'main', 'resources', 'plugin.yml');
    const yml = fs.readFileSync(pluginYml, 'utf8');
    if (!/^version: .*$/m.test(yml)) {
        console.log('plugin.yml has no "version:" line, left unchanged');
        return;
    }
    fs.writeFileSync(pluginYml, yml.replace(/^version: .*$/m, 'version: ' + nextVersion), 'utf8');
    console.log('Set plugin.yml version to ' + nextVersion);
}

const args = process.argv.slice(2);
if (args.includes('--next')) {
    const versionArg = args.find((arg) => /^\d/.test(arg));
    try {
        createNext(versionArg, !args.includes('--no-plugin-yml'));
    } catch (error) {
        console.error('Not created: ' + error.message);
        process.exit(1);
    }
    process.exit(0);
}
const check = args.includes('--check');
const fileArg = args.find((arg) => arg !== '--check');
const file = fileArg ? path.resolve(fileArg) : findLatestChangelog();
const original = fs.readFileSync(file, 'utf8');
const result = organize(original);

if (result.text === original) {
    console.log('Already organized: ' + path.basename(file));
    process.exit(0);
}
if (check) {
    console.log('Not organized: ' + path.basename(file) + ' (' + result.moved.length + ' entries would move)');
    result.moved.forEach((line) => console.log('  ' + line));
    process.exit(1);
}

fs.writeFileSync(file, result.text, 'utf8');
console.log('Organized ' + path.basename(file) + ': ' + result.moved.length + ' entries moved');
