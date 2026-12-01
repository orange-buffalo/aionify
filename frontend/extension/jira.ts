import icon from "../public/favicon.svg";
import { issueKeyPattern, type JiraMessage, type JiraReply } from "./tracking";

const breadcrumbs = '#jira-issue-header [data-component-selector="breadcrumbs-wrapper"] nav ol';
const currentIssue =
  '[data-testid="issue.views.issue-base.foundation.breadcrumbs.current-issue.item"][aria-current="page"]';
const summarySelectors = [
  '[data-testid="work.item.summary.heading"]',
  '[data-testid="issue-field-single-line-text-inline-edit-heading.ui.single-line-text-heading.read-view"]',
  '[data-testid="issue.views.issue-base.foundation.summary.heading"]',
];
const pollInterval = 10_000;

type Issue = { key: string; list: Element; header: Element };

function visibleIssue(): Issue | undefined {
  const url = new URL(location.href);
  const routeKey =
    url.pathname.match(/\/browse\/([A-Z][A-Z0-9_]*-\d+)(?:\/|$)/i)?.[1] ?? url.searchParams.get("selectedIssue");
  for (const list of document.querySelectorAll(breadcrumbs)) {
    if (!list.getClientRects().length || getComputedStyle(list).visibility !== "visible") continue;
    const key = list.querySelector(currentIssue)?.textContent?.trim().toUpperCase();
    if (key && issueKeyPattern.test(key) && (!routeKey || key === routeKey.toUpperCase())) {
      return { key, list, header: list.closest("#jira-issue-header")! };
    }
  }
}

function readSummary(issue: Issue): string {
  const scope = issue.header.closest('[data-testid="work-item-layout.content-section"]') ?? document;
  for (const selector of summarySelectors) {
    for (const heading of scope.querySelectorAll(selector)) {
      const text = heading.textContent?.trim();
      if (text && heading.getClientRects().length) return text.slice(0, 1000);
    }
  }
  return "";
}

async function send(message: JiraMessage): Promise<JiraReply> {
  try {
    return (await chrome.runtime.sendMessage(message)) ?? { allowed: false };
  } catch {
    // The browser can invalidate the script when the unpacked extension is reloaded.
    return { allowed: false };
  }
}

async function mount() {
  if (!(await send({ type: "authorize-jira" })).allowed) return;

  const item = document.createElement("li");
  item.className = "aionify-jira-control";
  const button = document.createElement("button");
  button.type = "button";
  const svg = new DOMParser().parseFromString(icon, "image/svg+xml").documentElement;
  svg.setAttribute("aria-hidden", "true");
  svg.setAttribute("focusable", "false");
  const label = document.createElement("span");
  button.append(svg, label);
  const status = document.createElement("span");
  status.setAttribute("role", "status");
  item.append(button, status);

  type State = { key: string; active?: boolean; pending: boolean; error?: string };
  let state: State | undefined;
  let frame = 0;
  let stopped = false;

  function render() {
    if (!state) return;
    const text = state.active ? "Stop time tracking" : "Start time tracking";
    if (label.textContent !== text) label.textContent = text;
    button.disabled = state.pending || state.active === undefined;
    button.title = `${text} in Aionify`;
    const error = state.error ?? "";
    if (status.textContent !== error) status.textContent = error;
  }

  function disconnect() {
    stopped = true;
    observer.disconnect();
    cancelAnimationFrame(frame);
    clearInterval(timer);
    window.removeEventListener("popstate", schedule);
    navigation?.removeEventListener("navigatesuccess", schedule);
    document.removeEventListener("visibilitychange", onVisibilityChange);
    item.remove();
  }

  async function refresh(message: Exclude<JiraMessage, { type: "authorize-jira" }>) {
    const current = state;
    if (!current || current.pending || current.key !== message.key) return;
    current.pending = true;
    if (message.type !== "status") render();
    const result = await send(message);
    if (stopped) return;
    if (!result.allowed) {
      disconnect();
      return;
    }
    current.pending = false;
    current.active = result.active;
    current.error = result.error;
    if (state === current) render();
  }

  function reconcile() {
    if (stopped) return;
    const issue = visibleIssue();
    if (!issue) {
      item.remove();
      state = undefined;
      return;
    }
    if (item.parentElement !== issue.list) issue.list.append(item);
    if (state?.key !== issue.key) {
      state = { key: issue.key, pending: false };
      render();
      void refresh({ type: "status", key: issue.key });
    }
  }

  function schedule() {
    if (frame) return;
    frame = requestAnimationFrame(() => {
      frame = 0;
      reconcile();
    });
  }

  function poll() {
    if (document.hidden) return;
    if (state) void refresh({ type: "status", key: state.key });
    else
      void send({ type: "authorize-jira" }).then(({ allowed }) => {
        if (!allowed && !stopped) disconnect();
      });
  }

  function onVisibilityChange() {
    if (document.hidden) return;
    reconcile();
    poll();
  }

  button.addEventListener("click", (event) => {
    if (!event.isTrusted) return;
    event.stopPropagation();
    const issue = visibleIssue();
    if (!issue || issue.key !== state?.key || issue.list !== item.parentElement || state.active === undefined) return;
    void refresh(
      state.active ? { type: "stop", key: issue.key } : { type: "start", key: issue.key, summary: readSummary(issue) }
    );
  });

  const observer = new MutationObserver(schedule);
  observer.observe(document.documentElement, {
    subtree: true,
    childList: true,
    characterData: true,
    attributes: true,
    attributeFilter: ["aria-current", "data-testid", "data-component-selector", "hidden", "class", "style"],
  });
  const navigation = (window as Window & { navigation?: EventTarget }).navigation;
  navigation?.addEventListener("navigatesuccess", schedule);
  window.addEventListener("popstate", schedule);
  document.addEventListener("visibilitychange", onVisibilityChange);
  const timer = setInterval(poll, pollInterval);
  reconcile();
}

void mount();
