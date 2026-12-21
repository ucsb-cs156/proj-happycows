import { render, screen } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "react-query";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import { vi } from "vitest";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import App from "../App";

vi.mock("main/pages/AdminResearchDataPage", () => ({
  default: () => "research-data",
}));
vi.mock("main/pages/NotFoundPage", () => ({
  default: () => "not-found",
}));

// Only admins: a file could tell an instructor who agreed (see issue #447).
describe("Research data route", () => {
  const axiosMock = new AxiosMockAdapter(axios);

  test.each([
    ["an admin", "adminUser", "research-data"],
    ["an instructor", "instructorUser", "not-found"],
    ["a player", "userOnly", "not-found"],
  ])("for %s", async (_who, user, expectedText) => {
    axiosMock.reset();
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures[user]);
    axiosMock.onPost("/api/currentUser/last-online").reply(200, {});
    window.history.pushState({}, "", "/admin/researchdata/3");

    render(
      <QueryClientProvider
        client={
          new QueryClient({ defaultOptions: { queries: { retry: false } } })
        }
      >
        <App />
      </QueryClientProvider>,
    );

    // The roles arrive after the first render, when no one is logged in.
    await vi.waitFor(() =>
      expect(axiosMock.history.post.length).toBeGreaterThan(0),
    );
    expect(await screen.findByText(expectedText)).toBeInTheDocument();
  });
});
