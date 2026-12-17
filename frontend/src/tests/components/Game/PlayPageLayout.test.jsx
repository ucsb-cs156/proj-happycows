import { fireEvent, render, screen } from "@testing-library/react";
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
import { setScreenWidth } from "tests/testutils/mockScreen";

describe("PlayPageLayout tests", () => {
  const axiosMock = new AxiosMockAdapter(axios);

  beforeEach(() => {
    axiosMock.reset();
    axiosMock
      .onGet("/api/profits/paged/gameid")
      .reply(200, pagedProfitsFixtures.onePage);
  });

  const renderLayout = (props) =>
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
            {...props}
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

  describe("chat", () => {
    const toggle = () => screen.queryByTestId("PlayPageLayout-chat-toggle");
    const card = () => screen.queryByTestId("PlayPageLayout-chat-card");

    test("is an open card below all of the others on a narrow screen", () => {
      setScreenWidth(991);
      renderLayout({ showChat: true });

      const column = screen.getByTestId("PlayPageLayout-sections").lastChild;
      expect(column).toHaveClass("col-12", { exact: true });
      expect(column).toContainElement(card());
      expect(card()).toHaveClass("mb-3");
      expect(card()).toContainElement(screen.getByTestId("ChatPanel"));
      expect(screen.getByText("Chat")).toHaveClass(
        "card-header",
        "woodenboardtable",
      );
      expect(screen.getByTestId("ChatPanel").parentElement).toHaveClass("p-2");

      expect(toggle()).not.toBeInTheDocument();
      expect(
        screen.queryByTestId("PlayPageLayout-chat-div"),
      ).not.toBeInTheDocument();
    });

    test("is a window with a button to open it on a wide screen", () => {
      setScreenWidth(992);
      renderLayout({ showChat: true });

      expect(card()).not.toBeInTheDocument();
      expect(screen.queryByTestId("ChatPanel")).not.toBeInTheDocument();

      fireEvent.click(toggle());
      expect(screen.getByTestId("PlayPageLayout-chat-div")).toContainElement(
        screen.getByTestId("ChatPanel"),
      );
      expect(card()).not.toBeInTheDocument();
    });

    test("changes between the two when the screen is turned", () => {
      setScreenWidth(768);
      renderLayout({ showChat: true });
      expect(card()).toBeInTheDocument();

      setScreenWidth(1024);
      expect(card()).not.toBeInTheDocument();
      expect(toggle()).toBeInTheDocument();

      setScreenWidth(768);
      expect(card()).toBeInTheDocument();
      expect(toggle()).not.toBeInTheDocument();
    });

    test("is on a narrow screen even when the farm is not shown", () => {
      setScreenWidth(390);
      renderLayout({ showChat: true, showFarm: false });

      expect(card()).toBeInTheDocument();
      expect(screen.queryByTestId("ManageCows")).not.toBeInTheDocument();
    });

    test.each([390, 1200])("is not offered when it is off, at %i", (width) => {
      setScreenWidth(width);
      renderLayout({ showChat: false });

      expect(card()).not.toBeInTheDocument();
      expect(toggle()).not.toBeInTheDocument();
    });
  });
});
