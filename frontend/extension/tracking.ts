import type { Settings } from "./settings";

export const issueKeyPattern = /^[A-Z][A-Z0-9_]*-\d{1,24}$/;

export type JiraMessage =
  | { type: "authorize-jira" }
  | { type: "status" | "stop"; key: string }
  | { type: "start"; key: string; summary: string };

export type JiraReply = { allowed: false } | { allowed: true; active?: boolean; error?: string };

export function matchesIssue(metadata: string[], key: string, origin: string, jiraSites: string[]): boolean {
  if (!metadata.includes(`jiraIssue=${key}`)) return false;
  const sites = metadata.filter((item) => item.startsWith("jiraSite="));
  // Legacy userscript entries have no site. Never guess which site they belong to.
  return sites.length ? sites.includes(`jiraSite=${origin}`) : jiraSites.length === 1 && jiraSites[0] === origin;
}

export async function track(
  { baseUrl, apiToken, jiraSites }: Settings,
  origin: string,
  message: Exclude<JiraMessage, { type: "authorize-jira" }>
): Promise<boolean> {
  async function request(action: "active" | "start" | "stop", body?: object): Promise<unknown> {
    const headers = new Headers({ Authorization: `Bearer ${apiToken}` });
    if (body) headers.set("Content-Type", "application/json");
    let response: Response;
    try {
      response = await fetch(`${baseUrl}/api/time-log-entries/${action}`, {
        method: action === "active" ? "GET" : "POST",
        headers,
        body: body ? JSON.stringify(body) : undefined,
        credentials: "omit",
        redirect: "error",
        cache: "no-store",
        signal: AbortSignal.timeout(10_000),
      });
    } catch {
      throw new Error("Couldn’t reach Aionify. Check the URL and your connection.");
    }
    if (response.status === 401) throw new Error("Aionify rejected the API token. Check the extension settings.");
    if (response.status === 429) throw new Error("Too many requests to Aionify. Try again later.");
    if (action === "active" && response.status === 404) {
      const error = await response.json().catch(() => null);
      if (error?.errorCode === "NO_ACTIVE_ENTRY") return null;
    }
    if (!response.ok) throw new Error(`Aionify couldn’t complete the request (HTTP ${response.status}).`);
    if (action === "active") return response.json();
  }

  const { key } = message;
  if (message.type === "start") {
    // The API stops any previously active entry when starting a new one.
    await request("start", {
      title: `${key} ${message.summary.trim()}`.trimEnd().slice(0, 1000),
      metadata: [`jiraIssue=${key}`, `jiraSite=${origin}`],
    });
    return true;
  }

  const entry = (await request("active")) as { metadata?: unknown } | null;
  const active = Array.isArray(entry?.metadata)
    ? matchesIssue(
        entry.metadata.filter((value): value is string => typeof value === "string"),
        key,
        origin,
        jiraSites
      )
    : false;
  // The state displayed in Jira may be stale; don't stop an unrelated entry.
  if (message.type === "stop" && active) await request("stop");
  return message.type === "status" && active;
}
