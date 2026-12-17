import { render, screen } from "@testing-library/react";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import { QueryClient, QueryClientProvider } from "react-query";
import { MemoryRouter } from "react-router";
import PlayPageLayout from "main/components/Game/PlayPageLayout";
import { currentUserFixtures } from "fixtures/currentUserFixtures";
import farmerFixtures from "fixtures/farmerFixtures";
import gamePlusFixtures from "fixtures/gamePlusFixtures";
import herdFixtures from "fixtures/herdFixtures";
import pagedProfitsFixtures from "fixtures/pagedProfitsFixtures";

describe("PlayPageLayout tests", () => {
  const axiosMock = new AxiosMockAdapter(axios);

  beforeEach(() => {
    axiosMock.reset();
    axiosMock
      .onGet("/api/profits/paged/gameid")
      .reply(200, pagedProfitsFixtures.onePage);
  });

  const renderLayout = () =>
    render(
      <QueryClientProvider client={new QueryClient()}>
        <MemoryRouter>
          <PlayPageLayout
            testid="PlayPageLayout"
            gameId={1}
            currentUser={currentUserFixtures.userOnly}
            gamePlus={gamePlusFixtures.threeGamePlus[0]}
            currentAnnouncements={[]}
            farmer={farmerFixtures.oneFarmer[0]}
            herds={{ data: herdFixtures.severalHerds }}
            showFarm={true}
            showChat={false}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );

  // The classes are what decides the layout. PlayPageLayoutWebIT checks the
  // result in a real browser, where screens can have different widths.
  test("puts each part of the farm in a column of its own, in order", () => {
    renderLayout();

    const sections = screen.getByTestId("PlayPageLayout-sections");
    expect(sections).toHaveClass("row", "gx-3", "gx-lg-0");

    const fullWidth = ["col-12"];
    const halfThenThird = ["col-md-6", "col-lg-4", "col-12", "mb-3"];
    const expected = [
      ["GamePlay", fullWidth],
      ["GameOverview", [...fullWidth, "mb-4"]],
      ["ManageCows", halfThenThird],
      ["FarmStats", halfThenThird],
      ["Profits", ["col-lg-4", "col-12", "mb-3"]],
      ["HerdList", fullWidth],
    ];

    expect(sections.children).toHaveLength(expected.length);
    expected.forEach(([testid, classes], index) => {
      const column = sections.children[index];
      expect(column).toContainElement(screen.getByTestId(testid));
      expect(column).toHaveClass(...classes, { exact: true });
    });
  });

  test("makes cards that are side by side the same height", () => {
    renderLayout();

    ["ManageCows", "FarmStats", "Profits"].forEach((testid) => {
      expect(screen.getByTestId(testid)).toHaveClass("h-100");
    });
  });
});
