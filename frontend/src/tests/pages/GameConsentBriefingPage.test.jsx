import { render, screen } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "react-query";
import { MemoryRouter, Route, Routes } from "react-router";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import GameConsentBriefingPage from "main/pages/GameConsentBriefingPage";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";
import * as useBackendModule from "main/utils/useBackend";
import { vi } from "vitest";

describe("GameConsentBriefingPage", () => {
  const axiosMock = new AxiosMockAdapter(axios);

  beforeEach(() => {
    axiosMock.reset();
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.userOnly);
    axiosMock
      .onGet("/api/systemInfo")
      .reply(200, systemInfoFixtures.showingNeither);
    axiosMock
      .onGet("/api/game/consent-briefing", { params: { gameId: "12" } })
      .reply(200, {
        id: 8,
        betaTestMode: false,
        content: { title: "Game briefing" },
      });
  });

  test("loads and displays the attached briefing", async () => {
    const queryClient = new QueryClient();
    const useBackendSpy = vi.spyOn(useBackendModule, "useBackend");
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter initialEntries={["/game/12/consent-briefing"]}>
          <Routes>
            <Route
              path="/game/:gameId/consent-briefing"
              element={<GameConsentBriefingPage />}
            />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(await screen.findByText("Game briefing")).toBeInTheDocument();
    expect(screen.getByText(/^46\.116\(b\)\(1\):/)).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: "Back to games" }),
    ).toHaveAttribute("href", "/");
    expect(useBackendSpy).toHaveBeenCalledWith(
      ["/api/game/consent-briefing?gameId=12"],
      {
        method: "GET",
        url: "/api/game/consent-briefing",
        params: { gameId: "12" },
      },
    );
    expect(
      queryClient.getQueryData([
        "/api/game/consent-briefing?gameId=12",
      ]),
    ).toMatchObject({ id: 8 });
    useBackendSpy.mockRestore();
  });
});
