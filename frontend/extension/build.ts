import { cp, mkdir, rm } from "node:fs/promises";
import { join, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { initWasm, Resvg } from "@resvg/resvg-wasm";
import manifest from "./manifest.json";

const [output, versionName] = process.argv.slice(2);
if (!output || !versionName) throw new Error("Expected an output directory and the Aionify version");
const version = versionName.match(/^\d+\.\d+\.\d+(?=$|[-+])/)?.[0];
if (!version) throw new Error(`Cannot use ${versionName} as a Chromium extension version`);

const outdir = resolve(output);
await rm(outdir, { recursive: true, force: true });
await mkdir(outdir, { recursive: true });

const { success, logs } = await Bun.build({
  entrypoints: ["background.ts", "jira.ts", "options.tsx"].map((name) => join(import.meta.dir, name)),
  outdir,
  target: "browser",
  format: "iife",
  minify: true,
  loader: { ".svg": "text" },
  define: { "process.env.NODE_ENV": JSON.stringify("production") },
});
if (!success) throw new AggregateError(logs, "Could not bundle the Chromium extension");

const tailwind = Bun.spawn(
  ["bun", "x", "@tailwindcss/cli", "-i", "extension/options.css", "-o", join(outdir, "options.css"), "--minify"],
  { cwd: join(import.meta.dir, ".."), stdout: "inherit", stderr: "inherit" }
);
if ((await tailwind.exited) !== 0) throw new Error("Could not compile the extension settings stylesheet");

for (const file of ["options.html", "jira.css"]) {
  await cp(join(import.meta.dir, file), join(outdir, file));
}
const svg = await Bun.file(join(import.meta.dir, "../public/favicon.svg")).text();
await Bun.write(join(outdir, "favicon.svg"), svg);

// Chromium requires raster icons in the manifest; use the same source as the web app and Jira button.
const wasmPath = fileURLToPath(import.meta.resolve("@resvg/resvg-wasm/index_bg.wasm"));
await initWasm(Bun.file(wasmPath).arrayBuffer());
for (const [size, file] of Object.entries(manifest.icons)) {
  const renderer = new Resvg(svg, { fitTo: { mode: "width", value: Number(size) } });
  const image = renderer.render();
  try {
    await Bun.write(join(outdir, file), image.asPng());
  } finally {
    image.free();
    renderer.free();
  }
}
await Bun.write(
  join(outdir, "manifest.json"),
  JSON.stringify({ ...manifest, version, version_name: versionName }, null, 2)
);
