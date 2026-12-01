export type Settings = {
  baseUrl: string;
  apiToken: string;
  jiraSites: string[];
};

export const emptySettings: Settings = { baseUrl: "", apiToken: "", jiraSites: [] };

function parseSite(input: string): URL {
  const text = input.trim();
  const invalidUrl =
    "Enter an HTTPS URL without a username, password, query or fragment. HTTP is allowed on localhost.";
  let url: URL;
  try {
    url = new URL(text);
  } catch {
    throw new Error(invalidUrl);
  }
  const loopback = url.hostname === "localhost" || url.hostname === "127.0.0.1";
  if (
    !(url.protocol === "https:" || (loopback && url.protocol === "http:")) ||
    url.username ||
    url.password ||
    url.hostname.includes("*") ||
    /[?#]/.test(text)
  ) {
    throw new Error(invalidUrl);
  }
  return url;
}

export function aionifyUrl(input: string): string {
  return parseSite(input).href.replace(/\/+$/, "");
}

export function jiraOrigin(input: string): string {
  const url = parseSite(input);
  if (url.pathname !== "/") {
    throw new Error("Enter the Jira site address without a path, for example https://team.atlassian.net.");
  }
  return url.origin;
}

// Chromium match patterns grant access to a scheme and host (ports are not supported).
// Separately check exact origins, including ports, before interacting with Jira or Aionify.
export function hostPermission(url: string): string {
  const { protocol, hostname } = new URL(url);
  return `${protocol}//${hostname}/*`;
}

export function hasAccess(url: string): Promise<boolean> {
  return chrome.permissions.contains({ origins: [hostPermission(url)] });
}

export type SettingsView = {
  baseUrl: string;
  connectionGranted: boolean;
  jiraSites: { origin: string; granted: boolean }[];
};

export type SettingsMessage =
  | { type: "get-settings" }
  | { type: "save-connection"; baseUrl: string; apiToken: string }
  | { type: "add-site" | "remove-site"; origin: string };
