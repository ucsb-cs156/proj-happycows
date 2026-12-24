import { render, screen } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "react-query";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import App from "../App";
import { vi } from "vitest";

vi.mock("main/pages/AdminConsentBriefingsPage", () => ({
  default: () => "consent-briefings-index",
}));
vi.mock("main/pages/AdminCreateConsentBriefingPage", () => ({
  default: () => "consent-briefing-create",
}));
vi.mock("main/pages/AdminEditConsentBriefingPage", () => ({
  default: () => "consent-briefing-edit",
}));
vi.mock("main/pages/AdminViewConsentBriefingPage", () => ({
  default: () => "consent-briefing-view",
}));
vi.mock("main/pages/AdminGameConsentBriefingsPage", () => ({
  default: () => "briefings-of-a-game",
}));
vi.mock("main/pages/NotFoundPage", () => ({
  default: () => "not-found",
}));
vi.mock("main/pages/MyConsentDecisionPage", () => ({
  default: () => "my-consent-decision",
}));

describe("Consent briefing routes", () => {
  const axiosMock = new AxiosMockAdapter(axios);

  beforeEach(() => {
    axiosMock.reset();
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.instructorUser);
    axiosMock.onPost("/api/currentUser/last-online").reply(200, {});
  });

  test.each([
    ["/admin/consent-briefings", "consent-briefings-index"],
    ["/admin/consent-briefings/create", "consent-briefing-create"],
    ["/admin/consent-briefings/7/edit", "consent-briefing-edit"],
    ["/admin/consent-briefings/7", "consent-briefing-view"],
    ["/admin/game-consent-briefings/12", "briefings-of-a-game"],
    // the same pages in the instructor view (#500)
    ["/instructor/consent-briefings", "consent-briefings-index"],
    ["/instructor/consent-briefings/create", "consent-briefing-create"],
    ["/instructor/consent-briefings/7/edit", "consent-briefing-edit"],
    ["/instructor/consent-briefings/7", "consent-briefing-view"],
    ["/instructor/game-consent-briefings/12", "briefings-of-a-game"],
  ])("instructor route %s renders its page", async (path, expectedText) => {
    window.history.pushState({}, "", path);
    const queryClient = new QueryClient({
      defaultOptions: { queries: { retry: false } },
    });

    render(
      <QueryClientProvider client={queryClient}>
        <App />
      </QueryClientProvider>,
    );

    expect(await screen.findByText(expectedText)).toBeInTheDocument();
  });

  test("admins can access the consent briefing list", async () => {
    axiosMock.reset();
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.adminUser);
    axiosMock.onPost("/api/currentUser/last-online").reply(200, {});
    window.history.pushState({}, "", "/admin/consent-briefings");
    const queryClient = new QueryClient({
      defaultOptions: { queries: { retry: false } },
    });

    render(
      <QueryClientProvider client={queryClient}>
        <App />
      </QueryClientProvider>,
    );

    expect(
      await screen.findByText("consent-briefings-index"),
    ).toBeInTheDocument();
  });

  test("a player can't open the briefings of a game", async () => {
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.userOnly);
    window.history.pushState({}, "", "/admin/game-consent-briefings/12");

    render(
      <QueryClientProvider client={new QueryClient()}>
        <App />
      </QueryClientProvider>,
    );

    // The roles arrive after the first render, when no one is logged in.
    await vi.waitFor(() =>
      expect(axiosMock.history.post.length).toBeGreaterThan(0),
    );
    expect(await screen.findByText("not-found")).toBeInTheDocument();
  });

  test("a player can open their own decision about a game", async () => {
    axiosMock.reset();
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.userOnly);
    axiosMock.onPost("/api/currentUser/last-online").reply(200, {});
    window.history.pushState({}, "", "/profile/consent/12");
    const queryClient = new QueryClient({
      defaultOptions: { queries: { retry: false } },
    });

    render(
      <QueryClientProvider client={queryClient}>
        <App />
      </QueryClientProvider>,
    );

    expect(await screen.findByText("my-consent-decision")).toBeInTheDocument();
  });
});
