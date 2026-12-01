import { describe, expect, test } from "bun:test";
import { aionifyUrl, hostPermission, jiraOrigin } from "./settings";
import { matchesIssue } from "./tracking";

describe("extension site settings", () => {
  test("only grants one scheme and host and preserves the exact site origin separately", () => {
    const origin = jiraOrigin("HTTPS://Team.Atlassian.net:8443/");
    expect(origin).toBe("https://team.atlassian.net:8443");
    expect(hostPermission(origin)).toBe("https://team.atlassian.net/*");
    expect(aionifyUrl("https://aionify.example.com/aionify/")).toBe("https://aionify.example.com/aionify");
  });

  test.each([
    "https://*.atlassian.net",
    "https://user:password@team.atlassian.net",
    "https://team.atlassian.net/browse/PROJ-2",
    "https://team.atlassian.net/?selectedIssue=PROJ-2",
    "http://team.atlassian.net",
    "file:///tmp",
  ])("rejects an invalid Jira address: %s", (input) => {
    expect(() => jiraOrigin(input)).toThrow();
  });
});

describe("Jira entry matching", () => {
  const first = "https://first.atlassian.net";
  const second = "https://second.atlassian.net";

  test("distinguishes the same issue key on different sites", () => {
    const metadata = ["jiraIssue=PROJ-2", `jiraSite=${first}`];
    expect(matchesIssue(metadata, "PROJ-2", first, [first, second])).toBe(true);
    expect(matchesIssue(metadata, "PROJ-2", second, [first, second])).toBe(false);
    expect(matchesIssue(metadata, "PROJ-1", first, [first, second])).toBe(false);
  });

  test("only matches userscript entries when one Jira site is configured", () => {
    const metadata = ["jiraIssue=PROJ-2"];
    expect(matchesIssue(metadata, "PROJ-2", first, [first])).toBe(true);
    expect(matchesIssue(metadata, "PROJ-2", first, [first, second])).toBe(false);
  });
});
