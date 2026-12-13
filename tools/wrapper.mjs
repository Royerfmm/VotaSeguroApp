// Runs the Maven or Gradle wrapper of the current folder on any operating system, so the workspace
// scripts of the monorepo work the same on Windows and in CI.
// Usage: node ../../tools/wrapper.mjs mvnw -B verify
import { spawnSync } from "node:child_process";

const [wrapper, ...args] = process.argv.slice(2);
if (!["mvnw", "gradlew"].includes(wrapper)) {
  console.error("Usage: node wrapper.mjs <mvnw|gradlew> [arguments...]");
  process.exit(2);
}

const windows = process.platform === "win32";
const command = windows ? `${wrapper}.cmd` : "sh";
const commandArgs = windows ? args : [wrapper, ...args];

const result = spawnSync(command, commandArgs, { stdio: "inherit", shell: windows });
process.exit(result.status ?? 1);
