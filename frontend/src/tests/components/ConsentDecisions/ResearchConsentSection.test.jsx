import { render, screen, waitFor, within } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "react-query";
import { MemoryRouter } from "react-router";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import ResearchConsentSection from "main/components/ConsentDecisions/ResearchConsentSection";
import { consentFixtures } from "fixtures/consentFixtures";

describe("ResearchConsentSection", () => {
  const axiosMock = new AxiosMockAdapter(axios);
  const { decisionsAboutThreeGames } = consentFixtures;

  beforeEach(() => {
    axiosMock.reset();
  });

  const renderSection = () =>
    render(
      <QueryClientProvider client={new QueryClient()}>
        <MemoryRouter>
          <ResearchConsentSection />
        </MemoryRouter>
      </QueryClientProvider>,
    );

  const dateOf = (instant) => new Date(instant).toLocaleDateString();

  test("lists the newest decision about each game", async () => {
    axiosMock
      .onGet("/api/consent-decisions/mine")
      .reply(200, decisionsAboutThreeGames);

    renderSection();

    const section = await screen.findByTestId("ResearchConsentSection");
    expect(
      within(section).getByRole("heading", { name: "Research consent" }),
    ).toBeInTheDocument();
    const rows = within(section).getAllByRole("row");
    expect(rows.map((row) => row.textContent)).toEqual([
      "GameYour decisionDate",
      `Chem CowsNo${dateOf("2026-12-05T18:00:00Z")}`,
      `Bio CowsYes${dateOf("2026-12-03T18:00:00Z")}`,
      `A deleted game (id 14)No${dateOf("2026-11-20T18:00:00Z")}`,
    ]);
    expect(screen.getByRole("link", { name: "Chem Cows" })).toHaveAttribute(
      "href",
      "/profile/consent/12",
    );
    expect(
      screen.getByRole("link", { name: "A deleted game (id 14)" }),
    ).toHaveAttribute("href", "/profile/consent/14");
  });

  test("is not shown to a player who was never asked", async () => {
    axiosMock.onGet("/api/consent-decisions/mine").reply(200, []);

    const { container } = renderSection();

    await waitFor(() => expect(axiosMock.history.get).toHaveLength(1));
    await new Promise((resolve) => setTimeout(resolve, 50));
    expect(container).toBeEmptyDOMElement();
  });
});
