import { render, screen } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "react-query";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import App from "../App";
import { vi } from "vitest";

vi.mock("main/pages/AdminBannedWordsPage", () => ({
  default: () => "banned-words",
}));
vi.mock("main/pages/NotFoundPage", () => ({ default: () => "not-found" }));

// See issue #498: instructors can manage the banned words too.
describe("The route to the banned words", () => {
  const axiosMock = new AxiosMockAdapter(axios);

  const renderAppAs = (user) => {
    axiosMock.reset();
    // somebody who isn't logged in gets 403
    axiosMock.onGet("/api/currentUser").reply(user ? 200 : 403, user);
    axiosMock.onPost("/api/currentUser/last-online").reply(200, {});
    window.history.pushState({}, "", "/admin/bannedwords");

    render(
      <QueryClientProvider
        client={
          new QueryClient({ defaultOptions: { queries: { retry: false } } })
        }
      >
        <App />
      </QueryClientProvider>,
    );
  };

  test.each([
    ["an instructor", apiCurrentUserFixtures.instructorUser],
    ["an admin", apiCurrentUserFixtures.adminUser],
  ])("%s can open the banned words", async (_name, user) => {
    renderAppAs(user);

    expect(await screen.findByText("banned-words")).toBeInTheDocument();
  });

  test.each([
    ["a player", apiCurrentUserFixtures.userOnly],
    ["somebody who isn't logged in", null],
  ])("%s can't open the banned words", async (_name, user) => {
    renderAppAs(user);

    expect(await screen.findByText("not-found")).toBeInTheDocument();
    expect(screen.queryByText("banned-words")).not.toBeInTheDocument();
  });
});
