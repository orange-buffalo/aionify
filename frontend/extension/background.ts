import {
  aionifyUrl,
  emptySettings,
  hasAccess,
  hostPermission,
  jiraOrigin,
  type Settings,
  type SettingsMessage,
  type SettingsView,
} from "./settings";
import { issueKeyPattern, track, type JiraMessage, type JiraReply } from "./tracking";

const settingsKey = "settings";
const scriptId = "aionify-jira";
const optionsUrl = chrome.runtime.getURL("options.html");

// Settings (in particular the bearer token) are not readable by content scripts.
const storageReady = chrome.storage.local.setAccessLevel({ accessLevel: "TRUSTED_CONTEXTS" });

async function readSettings(): Promise<Settings> {
  await storageReady;
  const stored = await chrome.storage.local.get<{ [settingsKey]: Settings }>({ [settingsKey]: emptySettings });
  return stored[settingsKey];
}

async function settingsView(settings: Settings): Promise<SettingsView> {
  return {
    baseUrl: settings.baseUrl,
    connectionGranted: !!settings.baseUrl && (await hasAccess(settings.baseUrl)),
    jiraSites: await Promise.all(
      settings.jiraSites.map(async (origin) => ({ origin, granted: await hasAccess(origin) }))
    ),
  };
}

async function reconcileScript(settings: Settings) {
  const granted = await Promise.all(
    settings.jiraSites.map(async (origin) => ((await hasAccess(origin)) ? origin : null))
  );
  const matches = [...new Set(granted.filter((site) => site !== null).map(hostPermission))].sort();
  const [existing] = await chrome.scripting.getRegisteredContentScripts({ ids: [scriptId] });
  if (!matches.length) {
    if (existing) await chrome.scripting.unregisterContentScripts({ ids: [scriptId] });
    return;
  }
  const script: chrome.scripting.RegisteredContentScript = {
    id: scriptId,
    matches,
    js: ["jira.js"],
    css: ["jira.css"],
    runAt: "document_idle",
  };
  if (!existing) await chrome.scripting.registerContentScripts([script]);
  else if (JSON.stringify(existing.matches?.sort()) !== JSON.stringify(matches)) {
    await chrome.scripting.updateContentScripts([script]);
  }
}

// Serialize settings edits and permission events so simultaneous options tabs cannot lose an edit.
let settingsQueue: Promise<unknown> = Promise.resolve();
function inSettingsQueue<T>(action: () => Promise<T>): Promise<T> {
  const operation = settingsQueue.then(action);
  settingsQueue = operation.catch(() => undefined);
  return operation;
}

async function editSettings(message: SettingsMessage): Promise<SettingsView> {
  let settings = await readSettings();
  let retired: string | undefined;
  if (message.type === "save-connection") {
    const baseUrl = aionifyUrl(message.baseUrl);
    const apiToken = message.apiToken.trim();
    if (!apiToken && (baseUrl !== settings.baseUrl || !settings.apiToken))
      throw new Error("Enter an Aionify API token.");
    if (!(await hasAccess(baseUrl))) throw new Error("Allow browser access to your Aionify instance before saving.");
    retired = settings.baseUrl;
    settings = { ...settings, baseUrl, apiToken: apiToken || settings.apiToken };
  } else if (message.type === "add-site" || message.type === "remove-site") {
    const origin = jiraOrigin(message.origin);
    if (message.type === "add-site") {
      if (!(await hasAccess(origin))) throw new Error("Allow browser access to the Jira site before adding it.");
      settings = { ...settings, jiraSites: [...new Set([...settings.jiraSites, origin])] };
    } else {
      retired = origin;
      settings = { ...settings, jiraSites: settings.jiraSites.filter((site) => site !== origin) };
    }
  }
  if (message.type !== "get-settings") {
    await chrome.storage.local.set({ [settingsKey]: settings });
    if (retired) {
      const stillUsed = [settings.baseUrl, ...settings.jiraSites].some(
        (site) => site && hostPermission(site) === hostPermission(retired)
      );
      if (!stillUsed) await chrome.permissions.remove({ origins: [hostPermission(retired)] });
    }
  }
  await reconcileScript(settings);
  return settingsView(settings);
}

function issueOrigin(sender: chrome.runtime.MessageSender): string | undefined {
  if (sender.id !== chrome.runtime.id || !sender.tab || sender.frameId !== 0 || !sender.url) return;
  const origin = new URL(sender.url).origin;
  if (sender.origin === origin) return origin;
}

// Serialize timer mutations across tabs, including the preflight check before stopping.
let mutationQueue: Promise<unknown> = Promise.resolve();
async function jiraRequest(origin: string, message: JiraMessage): Promise<JiraReply> {
  const settings = await readSettings();
  if (!settings.jiraSites.includes(origin) || !(await hasAccess(origin))) return { allowed: false };
  if (message.type === "authorize-jira") return { allowed: true };
  if (typeof message.key !== "string" || message.key.length > 100 || !issueKeyPattern.test(message.key)) {
    return { allowed: false };
  }
  if (message.type === "start" && typeof message.summary !== "string") return { allowed: false };
  if (!settings.baseUrl || !settings.apiToken || !(await hasAccess(settings.baseUrl))) {
    return { allowed: true, error: "Set up the Aionify connection in the extension settings." };
  }
  try {
    return { allowed: true, active: await track(settings, origin, message) };
  } catch (error) {
    return { allowed: true, error: error instanceof Error ? error.message : "Aionify tracking is unavailable." };
  }
}

chrome.runtime.onMessage.addListener((message, sender, reply) => {
  if (!message || typeof message !== "object") return;
  if (sender.id === chrome.runtime.id && sender.url === optionsUrl) {
    if (["get-settings", "save-connection", "add-site", "remove-site"].includes(message.type)) {
      inSettingsQueue(() => editSettings(message)).then(
        (settings) => reply({ settings }),
        (error) => reply({ error: error instanceof Error ? error.message : "Could not save extension settings." })
      );
      return true;
    }
    return;
  }
  const origin = issueOrigin(sender);
  if (origin && ["authorize-jira", "status", "start", "stop"].includes(message.type)) {
    const operation = mutationQueue.then(() => jiraRequest(origin, message));
    if (message.type === "start" || message.type === "stop") mutationQueue = operation.catch(() => undefined);
    operation.then(reply, () => reply({ allowed: false } satisfies JiraReply));
    return true;
  }
});

function refreshRegistration() {
  void inSettingsQueue(async () => reconcileScript(await readSettings())).catch(console.warn);
}

chrome.runtime.onInstalled.addListener(refreshRegistration);
chrome.runtime.onStartup.addListener(refreshRegistration);
chrome.permissions.onRemoved.addListener(refreshRegistration);
chrome.permissions.onAdded.addListener(refreshRegistration);
chrome.action.onClicked.addListener(() => chrome.runtime.openOptionsPage());
