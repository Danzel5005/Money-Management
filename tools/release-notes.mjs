// Dipakai .github/workflows/release.yml: memastikan tag sama dengan versi di
// build.gradle, lalu mencetak bagian CHANGELOG.md versi itu sebagai catatan rilis.
import { changelogSection, readVersion } from "./version.mjs";

const tag = process.argv[2] || "";
const { name } = readVersion();
const notes = changelogSection(name);

if (tag !== `v${name}`) {
  console.error(`Tag "${tag}" tidak sama dengan versi build.gradle "v${name}".`);
  process.exit(1);
}
if (!notes) {
  console.error(`CHANGELOG.md belum punya bagian "## ${name}".`);
  process.exit(1);
}
console.log(notes);
