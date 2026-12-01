import { useEffect, useState, type FormEvent } from "react";
import { createRoot } from "react-dom/client";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { FormMessage } from "@/components/ui/form-message";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Logo } from "@/components/ui/logo";
import { aionifyUrl, hostPermission, jiraOrigin, type SettingsMessage, type SettingsView } from "./settings";

async function send(message: SettingsMessage): Promise<SettingsView> {
  const response = await chrome.runtime.sendMessage(message);
  if (!response?.settings)
    throw new Error(response?.error ?? "Couldn’t reach the Aionify extension. Try reloading this page.");
  return response.settings;
}

async function requestAccess(url: string) {
  // Invoke directly from the submit/click handler; Chromium requires a user gesture.
  if (!(await chrome.permissions.request({ origins: [hostPermission(url)] }))) {
    throw new Error("Browser access wasn’t granted. No changes were saved.");
  }
}

function Options() {
  const [settings, setSettings] = useState<SettingsView>();
  const [baseUrl, setBaseUrl] = useState("");
  const [apiToken, setApiToken] = useState("");
  const [site, setSite] = useState("");
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState<{ type: "error" | "success"; message: string }>();
  const showError = (error: unknown) =>
    setNotice({ type: "error", message: error instanceof Error ? error.message : "Something went wrong. Try again." });

  useEffect(() => {
    send({ type: "get-settings" })
      .then((settings) => {
        setSettings(settings);
        setBaseUrl(settings.baseUrl);
      })
      .catch(showError);
  }, []);

  async function update(operation: () => Promise<void>, message: string) {
    setBusy(true);
    setNotice(undefined);
    try {
      await operation();
      setNotice({ type: "success", message });
    } catch (error) {
      showError(error);
    } finally {
      setBusy(false);
    }
  }

  function saveConnection(event: FormEvent) {
    event.preventDefault();
    void update(async () => {
      const url = aionifyUrl(baseUrl);
      const token = apiToken.trim();
      if (!token && url !== settings?.baseUrl) throw new Error("Enter an Aionify API token.");
      await requestAccess(url);
      const saved = await send({ type: "save-connection", baseUrl: url, apiToken: token });
      setSettings(saved);
      setBaseUrl(saved.baseUrl);
      setApiToken("");
    }, "Aionify connection settings saved.");
  }

  function addSite(input: string) {
    void update(async () => {
      const origin = jiraOrigin(input);
      await requestAccess(origin);
      setSettings(await send({ type: "add-site", origin }));
      setSite("");
    }, "Jira site allowed. Reload any open Jira tabs to show the tracking button.");
  }

  function removeSite(origin: string) {
    void update(async () => {
      setSettings(await send({ type: "remove-site", origin }));
    }, "Jira site removed.");
  }

  return (
    <main className="mx-auto flex min-h-screen w-full max-w-2xl flex-col gap-5 px-4 py-8 sm:px-6 sm:py-12">
      <header className="space-y-2">
        <Logo width={150} height={35} className="-ml-2 mb-3" />
        <h1 className="text-3xl font-semibold tracking-tight text-foreground">Aionify for Jira</h1>
        <p className="text-sm text-foreground/80">Start and stop Aionify time tracking from your Jira work items.</p>
      </header>

      <div aria-live="polite" className="empty:hidden [&>div]:mb-0">
        {notice && <FormMessage {...notice} onClose={() => setNotice(undefined)} />}
      </div>
      {!settings && !notice && <p className="text-sm text-foreground">Loading settings…</p>}

      {settings && (
        <>
          <Card className="border-border">
            <CardHeader>
              <CardTitle>Aionify connection</CardTitle>
              <CardDescription>Connect to the Aionify instance where your time entries are saved.</CardDescription>
            </CardHeader>
            <CardContent>
              <form className="space-y-4" onSubmit={saveConnection}>
                <fieldset className="space-y-4" disabled={busy}>
                  <div className="space-y-2">
                    <Label htmlFor="base-url" className="text-foreground">
                      Aionify URL
                    </Label>
                    <Input
                      id="base-url"
                      type="url"
                      className="text-foreground"
                      placeholder="https://aionify.example.com"
                      value={baseUrl}
                      onChange={(event) => setBaseUrl(event.target.value)}
                      required
                    />
                  </div>
                  <div className="space-y-2">
                    <Label htmlFor="api-token" className="text-foreground">
                      API token
                    </Label>
                    <Input
                      id="api-token"
                      type="password"
                      className="text-foreground"
                      autoComplete="off"
                      placeholder={
                        settings.baseUrl ? "Leave blank to keep the saved token" : "Paste a dedicated API token"
                      }
                      value={apiToken}
                      onChange={(event) => setApiToken(event.target.value)}
                      required={!settings.baseUrl}
                      aria-describedby="token-hint"
                    />
                    <p id="token-hint" className="text-xs text-foreground/75">
                      Create a dedicated token in Aionify under Settings → API Access Tokens. It’s stored locally and
                      never shared with Jira.
                    </p>
                  </div>
                  {settings.baseUrl && !settings.connectionGranted && (
                    <p className="text-sm text-destructive">
                      Browser access was revoked. Save the connection to grant access again.
                    </p>
                  )}
                  <Button type="submit">Save connection</Button>
                </fieldset>
              </form>
            </CardContent>
          </Card>

          <Card className="border-border">
            <CardHeader>
              <CardTitle>Jira sites</CardTitle>
              <CardDescription>Allow only the sites where you want Aionify to appear.</CardDescription>
            </CardHeader>
            <CardContent className="space-y-4">
              {settings.jiraSites.length ? (
                <ul className="divide-y divide-border rounded-md border border-border">
                  {settings.jiraSites.map(({ origin, granted }) => (
                    <li key={origin} className="flex flex-wrap items-center justify-between gap-2 px-3 py-2">
                      <div className="min-w-0 text-sm text-foreground">
                        <span className="break-all text-foreground">{origin}</span>
                        {!granted && <p className="text-xs text-destructive">Browser access revoked</p>}
                      </div>
                      <div className="flex gap-2">
                        {!granted && (
                          <Button variant="outline" size="sm" onClick={() => addSite(origin)} disabled={busy}>
                            Allow again
                          </Button>
                        )}
                        <Button
                          variant="ghost"
                          size="sm"
                          className="text-foreground"
                          onClick={() => removeSite(origin)}
                          disabled={busy}
                          aria-label={`Remove ${origin}`}
                        >
                          Remove
                        </Button>
                      </div>
                    </li>
                  ))}
                </ul>
              ) : (
                <p className="text-sm text-foreground/75">No Jira sites have been added yet.</p>
              )}
              <form
                onSubmit={(event) => {
                  event.preventDefault();
                  addSite(site);
                }}
              >
                <fieldset className="space-y-2" disabled={busy}>
                  <Label htmlFor="jira-site" className="text-foreground">
                    Jira site address
                  </Label>
                  <div className="flex flex-col gap-2 sm:flex-row">
                    <Input
                      id="jira-site"
                      type="url"
                      className="text-foreground"
                      placeholder="https://team.atlassian.net"
                      aria-describedby="site-hint"
                      value={site}
                      onChange={(event) => setSite(event.target.value)}
                      required
                    />
                    <Button type="submit" variant="outline">
                      Allow Jira site
                    </Button>
                  </div>
                  <p id="site-hint" className="text-xs text-foreground/75">
                    Your browser asks for permission when this extension doesn’t already have access to the host.
                  </p>
                </fieldset>
              </form>
            </CardContent>
          </Card>
        </>
      )}
    </main>
  );
}

createRoot(document.getElementById("root")!).render(<Options />);
