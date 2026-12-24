import {
  act,
  fireEvent,
  render,
  screen,
  waitFor,
} from "@testing-library/react";
import { MemoryRouter as Router } from "react-router";
import GameForm from "main/components/Game/GameForm";
import { QueryClient, QueryClientProvider } from "react-query";
import gameFixtures from "fixtures/gameFixtures";
import coursesFixtures from "fixtures/coursesFixtures";
import AxiosMockAdapter from "axios-mock-adapter";
import axios from "axios";
import healthUpdateStrategyListFixtures from "fixtures/healthUpdateStrategyListFixtures";
import { vi } from "vitest";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";

// Next line uses technique from https://www.chakshunyu.com/blog/how-to-spy-on-a-named-import-in-jest/
import * as useBackendModule from "main/utils/useBackend";

const mockedNavigate = vi.fn();

vi.mock("react-router", async () => ({
  ...(await vi.importActual("react-router")),
  useNavigate: () => mockedNavigate,
}));

describe("GameForm tests", () => {
  const axiosMock = new AxiosMockAdapter(axios);

  beforeEach(() => {
    vi.clearAllMocks();
    axiosMock
      .onGet("/api/course/managed")
      .reply(200, coursesFixtures.threeCourses);
    axiosMock.onGet("/api/consent-briefings").reply(200, null);
  });

  it("offers an instructor only courses they manage", async () => {
    axiosMock
      .onGet("/api/currentUser")
      .replyOnce(200, apiCurrentUserFixtures.instructorUser);
    axiosMock
      .onGet("/api/course/managed")
      .reply(200, [coursesFixtures.threeCourses[0]]);
    axiosMock.onGet("/api/game/defaults").replyOnce(200, {});
    axiosMock
      .onGet("/api/game/all-health-update-strategies")
      .replyOnce(200, healthUpdateStrategyListFixtures.real);
    render(
      <QueryClientProvider client={new QueryClient()}>
        <Router>
          <GameForm submitAction={vi.fn()} />
        </Router>
      </QueryClientProvider>,
    );
    await waitFor(() =>
      expect(
        axiosMock.history.get.some(
          (request) => request.url === "/api/course/managed",
        ),
      ).toBe(true),
    );
    await waitFor(() =>
      expect(screen.getByTestId("GameForm-courseId").options).toHaveLength(2),
    );
  });

  it("leaves a game that is in no course in no course", async () => {
    const submitAction = vi.fn();
    axiosMock
      .onGet("/api/game/all-health-update-strategies")
      .replyOnce(200, healthUpdateStrategyListFixtures.real);
    render(
      <QueryClientProvider client={new QueryClient()}>
        <Router>
          <GameForm
            initialGame={{
              ...gameFixtures.threeGame[0],
              lastDate: "2022-06-05T15:50:10",
              courseId: null,
            }}
            submitAction={submitAction}
          />
        </Router>
      </QueryClientProvider>,
    );
    expect(await screen.findByTestId("GameForm-courseId")).toHaveValue("");

    fireEvent.click(screen.getByTestId("GameForm-Submit-Button"));

    await waitFor(() => expect(submitAction).toHaveBeenCalled());
    expect(submitAction.mock.calls[0][0].courseId).toBeNull();
  });

  it("offers an admin every course, as the courses they can manage", async () => {
    axiosMock.resetHistory();
    axiosMock
      .onGet("/api/currentUser")
      .replyOnce(200, apiCurrentUserFixtures.adminUser);
    axiosMock.onGet("/api/game/defaults").replyOnce(200, {});
    axiosMock
      .onGet("/api/game/all-health-update-strategies")
      .replyOnce(200, healthUpdateStrategyListFixtures.real);

    render(
      <QueryClientProvider client={new QueryClient()}>
        <Router>
          <GameForm submitAction={vi.fn()} />
        </Router>
      </QueryClientProvider>,
    );

    // the three courses, and No Course
    await waitFor(() =>
      expect(screen.getByTestId("GameForm-courseId").options).toHaveLength(4),
    );
    expect(
      axiosMock.history.get.some(
        (request) => request.url === "/api/course/all",
      ),
    ).toBe(false);
  });

  it("renders correctly", async () => {
    const submitAction = vi.fn();

    axiosMock
      .onGet("/api/game/all-health-update-strategies")
      .reply(200, healthUpdateStrategyListFixtures.real);

    render(
      <QueryClientProvider client={new QueryClient()}>
        <Router>
          <GameForm submitAction={submitAction} />
        </Router>
      </QueryClientProvider>,
    );

    expect(await screen.findByText(/Game Name/)).toBeInTheDocument();

    [
      /Starting Balance/,
      /Cow Price/,
      /Purchase Fee/,
      /Selling Fee/,
      /Milk Price/,
      /Starting Date/,
      /Last Date/,
      /Degradation Rate/,
      /Capacity Per User/,
      /Carrying Capacity/,
      /When below capacity/,
      /When above capacity/,
    ].forEach((pattern) => {
      expect(screen.getByText(pattern)).toBeInTheDocument();
    });
    expect(screen.getByText(/Create/)).toBeInTheDocument();
    expect(screen.getByTestId("GameForm-Submit-Button")).toHaveTextContent(
      "Create",
    );
  });

  it("has validation errors for required fields", async () => {
    const submitAction = vi.fn();

    axiosMock
      .onGet("/api/game/all-health-update-strategies")
      .reply(200, healthUpdateStrategyListFixtures.real);

    render(
      <QueryClientProvider client={new QueryClient()}>
        <Router>
          <GameForm submitAction={submitAction} buttonLabel="Create New Game" />
        </Router>
      </QueryClientProvider>,
    );

    expect(await screen.findByTestId("GameForm-name")).toBeInTheDocument();
    const submitButton = screen.getByTestId("GameForm-Submit-Button");
    expect(submitButton).toBeInTheDocument();
    expect(screen.getByTestId("GameForm-Submit-Button")).toHaveTextContent(
      "Create New Game",
    );

    fireEvent.change(screen.getByTestId("GameForm-degradationRate"), {
      target: { value: "" },
    });
    fireEvent.change(screen.getByTestId("GameForm-carryingCapacity"), {
      target: { value: "" },
    });

    //Check default empty field
    fireEvent.click(submitButton);
    expect(
      await screen.findByText("Game name is required"),
    ).toBeInTheDocument();
    expect(
      screen.getByText("Degradation rate is required"),
    ).toBeInTheDocument();
    expect(
      screen.getByText("Carrying capacity is required"),
    ).toBeInTheDocument();
    expect(
      screen.getByText("Capacity Per User is required"),
    ).toBeInTheDocument();

    //Clear Default Values
    fireEvent.change(screen.getByTestId("GameForm-milkPrice"), {
      target: { value: "" },
    });
    fireEvent.change(screen.getByTestId("GameForm-cowPrice"), {
      target: { value: "" },
    });
    fireEvent.change(screen.getByTestId("GameForm-startingBalance"), {
      target: { value: "" },
    });
    fireEvent.change(screen.getByTestId("GameForm-purchaseFee"), {
      target: { value: "" },
    });
    fireEvent.change(screen.getByTestId("GameForm-sellingFee"), {
      target: { value: "" },
    });
    expect(
      await screen.findByText("Cow price is required"),
    ).toBeInTheDocument();
    expect(screen.getByText("Milk price is required")).toBeInTheDocument();
    expect(
      screen.getByText("Starting Balance is required"),
    ).toBeInTheDocument();
    expect(screen.getByText("Purchase fee is required")).toBeInTheDocument();
    expect(screen.getByText("Selling fee is required")).toBeInTheDocument();

    //Reset to Invalid Values
    fireEvent.change(screen.getByTestId("GameForm-milkPrice"), {
      target: { value: "-1" },
    });
    fireEvent.change(screen.getByTestId("GameForm-cowPrice"), {
      target: { value: "-1" },
    });
    fireEvent.change(screen.getByTestId("GameForm-startingBalance"), {
      target: { value: "-1" },
    });
    fireEvent.change(screen.getByTestId("GameForm-purchaseFee"), {
      target: { value: "-1" },
    });
    fireEvent.change(screen.getByTestId("GameForm-sellingFee"), {
      target: { value: "-1" },
    });
    fireEvent.change(screen.getByTestId("GameForm-startingDate"), {
      target: { value: NaN },
    });
    fireEvent.change(screen.getByTestId("GameForm-lastDate"), {
      target: { value: NaN },
    });
    fireEvent.click(submitButton);

    //Await
    await screen.findByTestId("GameForm-milkPrice");

    [
      "GameForm-name",
      "GameForm-degradationRate",
      "GameForm-capacityPerUser",
      "GameForm-carryingCapacity",
      "GameForm-milkPrice",
      "GameForm-cowPrice",
      "GameForm-startingBalance",
      "GameForm-purchaseFee",
      "GameForm-sellingFee",
      "GameForm-startingDate",
      "GameForm-lastDate",
    ].forEach((item) => {
      const element = screen.getByTestId(item);
      expect(element).toBeInTheDocument();
      expect(element).toHaveClass("is-invalid");
    });

    // check that the other testids are present

    ["GameForm-showChat"].forEach((testid) => {
      const element = screen.getByTestId(testid);
      expect(element).toBeInTheDocument();
    });

    expect(submitAction).not.toBeCalled();
  });

  it("Check Default Values and correct styles", async () => {
    const curr = new Date();
    const today = curr.toLocaleDateString("en-CA"); // Canadian english gives YYYY-MM-DD
    const fourMonthsLater = new Date(
      curr.getFullYear(),
      curr.getMonth() + 4,
      curr.getDate(),
    ).toLocaleDateString("en-CA");
    const DefaultVals = {
      name: "",
      startingBalance: 10000,
      cowPrice: 100,
      milkPrice: 1,
      degradationRate: 0.001,
      carryingCapacity: 100,
      purchaseFee: 0,
      sellingFee: 0,
      startingDate: today,
      lastDate: fourMonthsLater,
    };

    axiosMock
      .onGet("/api/game/all-health-update-strategies")
      .reply(200, healthUpdateStrategyListFixtures.real);

    render(
      <QueryClientProvider client={new QueryClient()}>
        <Router>
          <GameForm />
        </Router>
      </QueryClientProvider>,
    );

    expect(await screen.findByTestId("GameForm-name")).toBeInTheDocument();
    [
      "name",
      "degradationRate",
      "carryingCapacity",
      "milkPrice",
      "cowPrice",
      "purchaseFee",
      "sellingFee",
      "startingBalance",
      "startingDate",
      "lastDate",
    ].forEach((item) => {
      const element = screen.getByTestId(`GameForm-${item}`);
      expect(element).toHaveValue(DefaultVals[item]);
    });
    expect(screen.getByTestId("GameForm-hidden")).toBeInTheDocument();

    // Check Style
    expect(screen.getByTestId("GameForm-r0")).toHaveStyle("width: 80%");
    expect(screen.getByTestId("GameForm-r1")).toHaveStyle("width: 80%");
    expect(screen.getByTestId("GameForm-r2")).toHaveStyle("width: 80%");
    expect(screen.getByTestId("GameForm-r-fees")).toHaveStyle("width: 80%");
    expect(screen.getByTestId("GameForm-r3")).toHaveStyle("width: 300px");
    expect(screen.getByTestId("GameForm-r3")).toHaveStyle("height: 50px");
    expect(screen.getByTestId("GameForm-r4")).toHaveStyle("width: 300px");
    expect(screen.getByTestId("GameForm-r4")).toHaveStyle("height: 50px");
    expect(screen.getByTestId("GameForm-Submit-Button")).toHaveStyle(
      "width: 30%",
    );
  });

  it("has validation errors for values out of range", async () => {
    const submitAction = vi.fn();

    axiosMock
      .onGet("/api/game/all-health-update-strategies")
      .reply(200, healthUpdateStrategyListFixtures.real);

    render(
      <QueryClientProvider client={new QueryClient()}>
        <Router>
          <GameForm submitAction={submitAction} buttonLabel="Create" />
        </Router>
      </QueryClientProvider>,
    );

    expect(
      await screen.findByTestId("GameForm-Submit-Button"),
    ).toBeInTheDocument();
    const submitButton = screen.getByTestId("GameForm-Submit-Button");
    expect(submitButton).toBeInTheDocument();

    fireEvent.change(screen.getByTestId("GameForm-startingBalance"), {
      target: { value: "-1" },
    });
    fireEvent.change(screen.getByTestId("GameForm-purchaseFee"), {
      target: { value: "-1" },
    });
    fireEvent.change(screen.getByTestId("GameForm-sellingFee"), {
      target: { value: "-1" },
    });
    fireEvent.click(submitButton);
    await screen.findByText(/Starting Balance must be ≥ 0.00/i);

    fireEvent.click(submitButton);
    await screen.findByText(/Purchase fee must be ≥ 0.00/i);
    await screen.findByText(/Selling fee must be ≥ 0.00/i);

    fireEvent.change(screen.getByTestId("GameForm-cowPrice"), {
      target: { value: "-1" },
    });
    fireEvent.click(submitButton);
    await screen.findByText(/Cow price must be ≥ 0.01/i);

    fireEvent.change(screen.getByTestId("GameForm-milkPrice"), {
      target: { value: "-1" },
    });
    fireEvent.click(submitButton);
    await screen.findByText(/Milk price must be ≥ 0.01/i);

    fireEvent.change(screen.getByTestId("GameForm-degradationRate"), {
      target: { value: "-1" },
    });
    fireEvent.click(submitButton);
    await screen.findByText(/Degradation rate must be ≥ 0/i);

    fireEvent.change(screen.getByTestId("GameForm-carryingCapacity"), {
      target: { value: "-1" },
    });
    fireEvent.click(submitButton);
    await screen.findByText(/Carrying Capacity must be ≥ 1/i);

    expect(submitAction).not.toBeCalled();
  });

  it("renders correctly when an initialGame is passed in", async () => {
    axiosMock
      .onGet("/api/game/all-health-update-strategies")
      .reply(200, healthUpdateStrategyListFixtures.real);

    render(
      <QueryClientProvider client={new QueryClient()}>
        <Router>
          <GameForm initialGame={gameFixtures.threeGame[0]} />
        </Router>
      </QueryClientProvider>,
    );

    expect(await screen.findByText(/Id/)).toBeInTheDocument();

    expect(screen.getByTestId("GameForm-id")).toHaveValue(
      `${gameFixtures.threeGame[0].id}`,
    );
    expect(screen.getByTestId("GameForm-name")).toHaveValue(
      gameFixtures.threeGame[0].name,
    );
    expect(screen.getByTestId("GameForm-startingBalance")).toHaveValue(
      gameFixtures.threeGame[0].startingBalance,
    );
    expect(screen.getByTestId("GameForm-cowPrice")).toHaveValue(
      gameFixtures.threeGame[0].cowPrice,
    );

    await screen.findByTestId("aboveCapacityHealthUpdateStrategy-Noop");
    expect(
      screen.getByTestId("belowCapacityHealthUpdateStrategy-Noop"),
    ).toBeInTheDocument();
  });

  it("renders correctly with date cut off", async () => {
    axiosMock
      .onGet("/api/game/all-health-update-strategies")
      .reply(200, healthUpdateStrategyListFixtures.real);

    render(
      <QueryClientProvider client={new QueryClient()}>
        <Router>
          <GameForm initialGame={gameFixtures.threeGame[0]} />
        </Router>
      </QueryClientProvider>,
    );

    expect(await screen.findByText(/Id/)).toBeInTheDocument();
    expect(screen.getByTestId("GameForm-startingDate")).toHaveValue(
      gameFixtures.threeGame[0].startingDate.split("T")[0],
    );
    expect(screen.getByTestId("GameForm-lastDate")).toHaveValue(
      gameFixtures.threeGame[0].lastDate.split("T")[0],
    );
  });

  it("shows explanatory tooltips over the starting and last date fields", async () => {
    axiosMock
      .onGet("/api/game/all-health-update-strategies")
      .reply(200, healthUpdateStrategyListFixtures.real);

    render(
      <QueryClientProvider client={new QueryClient()}>
        <Router>
          <GameForm />
        </Router>
      </QueryClientProvider>,
    );

    expect(await screen.findByTestId("GameForm-name")).toBeInTheDocument();

    fireEvent.mouseOver(screen.getByTestId("GameForm-startingDate"));
    expect(
      await screen.findByText(
        "The first day of play: the game begins at midnight (00:00) at the start of this date.",
      ),
    ).toBeInTheDocument();

    fireEvent.mouseOver(screen.getByTestId("GameForm-lastDate"));
    expect(
      await screen.findByText(
        "The last day of play: the game ends at midnight at the end of this date.",
      ),
    ).toBeInTheDocument();
  });

  it("has validation errors when dates are missing", async () => {
    const submitAction = vi.fn();

    axiosMock
      .onGet("/api/game/all-health-update-strategies")
      .reply(200, healthUpdateStrategyListFixtures.real);

    render(
      <QueryClientProvider client={new QueryClient()}>
        <Router>
          <GameForm submitAction={submitAction} />
        </Router>
      </QueryClientProvider>,
    );

    expect(await screen.findByTestId("GameForm-name")).toBeInTheDocument();

    fireEvent.change(screen.getByTestId("GameForm-startingDate"), {
      target: { value: "" },
    });
    fireEvent.change(screen.getByTestId("GameForm-lastDate"), {
      target: { value: "" },
    });
    fireEvent.click(screen.getByTestId("GameForm-Submit-Button"));

    expect(
      await screen.findByText("Starting date is required"),
    ).toBeInTheDocument();
    expect(screen.getByText("Last date is required")).toBeInTheDocument();
    expect(submitAction).not.toBeCalled();
  });

  it("requires the last date to be after the starting date", async () => {
    const submitAction = vi.fn();

    axiosMock
      .onGet("/api/game/all-health-update-strategies")
      .reply(200, healthUpdateStrategyListFixtures.real);

    render(
      <QueryClientProvider client={new QueryClient()}>
        <Router>
          <GameForm submitAction={submitAction} />
        </Router>
      </QueryClientProvider>,
    );

    expect(await screen.findByTestId("GameForm-name")).toBeInTheDocument();

    fireEvent.change(screen.getByTestId("GameForm-name"), {
      target: { value: "My Game" },
    });
    fireEvent.change(screen.getByTestId("GameForm-capacityPerUser"), {
      target: { value: "5" },
    });
    fireEvent.change(screen.getByTestId("GameForm-startingDate"), {
      target: { value: "2024-05-10" },
    });

    // equal dates are invalid: the last date must be strictly after
    fireEvent.change(screen.getByTestId("GameForm-lastDate"), {
      target: { value: "2024-05-10" },
    });
    fireEvent.click(screen.getByTestId("GameForm-Submit-Button"));
    expect(
      await screen.findByText("Last date must be after starting date"),
    ).toBeInTheDocument();
    expect(submitAction).not.toBeCalled();

    // an earlier date is also invalid
    fireEvent.change(screen.getByTestId("GameForm-lastDate"), {
      target: { value: "2024-05-09" },
    });
    fireEvent.click(screen.getByTestId("GameForm-Submit-Button"));
    expect(
      await screen.findByText("Last date must be after starting date"),
    ).toBeInTheDocument();
    expect(submitAction).not.toBeCalled();

    // a later date is valid
    fireEvent.change(screen.getByTestId("GameForm-lastDate"), {
      target: { value: "2024-05-11" },
    });
    fireEvent.click(screen.getByTestId("GameForm-Submit-Button"));
    await waitFor(() => {
      expect(submitAction).toBeCalled();
    });
    expect(
      screen.queryByText("Last date must be after starting date"),
    ).not.toBeInTheDocument();
  });

  it("renders correctly when an initialGame is not passed in", async () => {
    const curr = new Date();
    const today = curr.toLocaleDateString("en-CA"); // Canadian english gives YYYY-MM-DD
    const fourMonthsLater = new Date(
      curr.getFullYear(),
      curr.getMonth() + 4,
      curr.getDate(),
    ).toLocaleDateString("en-CA");
    const DefaultVals = {
      name: "",
      startingBalance: 10000,
      cowPrice: 100,
      milkPrice: 1,
      degradationRate: 0.001,
      carryingCapacity: 100,
      startingDate: today,
      lastDate: fourMonthsLater,
      aboveCapacityStrategy: "Linear",
      belowCapacityStrategy: "Constant",
    };
    axiosMock
      .onGet("/api/game/all-health-update-strategies")
      .reply(200, healthUpdateStrategyListFixtures.real);
    axiosMock.onGet("/api/game/defaults").reply(200, DefaultVals);

    render(
      <QueryClientProvider client={new QueryClient()}>
        <Router>
          <GameForm />
        </Router>
      </QueryClientProvider>,
    );

    expect(await screen.findByTestId("GameForm-name")).toBeInTheDocument();
    [
      "name",
      "degradationRate",
      "carryingCapacity",
      "milkPrice",
      "cowPrice",
      "startingBalance",
      "startingDate",
      "lastDate",
    ].forEach((item) => {
      const element = screen.getByTestId(`GameForm-${item}`);
      expect(element).toHaveValue(DefaultVals[item]);
    });
    expect(await screen.findByText(/When below capacity/)).toBeInTheDocument();

    expect(
      screen.getByTestId("aboveCapacityHealthUpdateStrategy-Linear"),
    ).toBeInTheDocument();
    expect(
      screen.getByTestId("aboveCapacityHealthUpdateStrategy-Linear"),
    ).toHaveAttribute("selected");
    expect(
      screen.getByTestId("belowCapacityHealthUpdateStrategy-Constant"),
    ).toBeInTheDocument();
    expect(
      screen.getByTestId("belowCapacityHealthUpdateStrategy-Constant"),
    ).toHaveAttribute("selected");
  });

  test("loads briefing options and preserves the user's selection while editing", async () => {
    axiosMock
      .onGet("/api/game/all-health-update-strategies")
      .reply(200, healthUpdateStrategyListFixtures.real);
    axiosMock.onGet("/api/consent-briefings").reply(200, [
      { id: 7, content: { title: "My study" }, betaTestMode: false },
      { id: 8, content: {}, betaTestMode: true },
      { id: 9, betaTestMode: true },
    ]);

    const initialGame = {
      ...gameFixtures.threeGame[0],
      consentBriefingId: 7,
    };
    const queryClient = new QueryClient();
    const { rerender } = render(
      <QueryClientProvider client={queryClient}>
        <Router>
          <GameForm initialGame={initialGame} />
        </Router>
      </QueryClientProvider>,
    );

    const select = await screen.findByTestId("GameForm-consentBriefingId");
    await waitFor(() => expect(select).toHaveValue("7"));
    expect(
      screen.getByRole("option", { name: "7: My study (approved)" }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("option", { name: "8: No title (beta testing)" }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("option", { name: "9: No title (beta testing)" }),
    ).toBeInTheDocument();
    // the game's briefing is in the list, so it is not added again
    expect(
      screen.queryByRole("option", { name: "Current briefing 7" }),
    ).not.toBeInTheDocument();

    rerender(
      <QueryClientProvider client={queryClient}>
        <Router>
          <GameForm initialGame={{ ...initialGame, consentBriefingId: 8 }} />
        </Router>
      </QueryClientProvider>,
    );
    await waitFor(() => expect(select).toHaveValue("8"));

    fireEvent.change(select, { target: { value: "7" } });
    rerender(
      <QueryClientProvider client={queryClient}>
        <Router>
          <GameForm initialGame={{ ...initialGame, consentBriefingId: 8 }} />
        </Router>
      </QueryClientProvider>,
    );
    expect(select).toHaveValue("7");
  });

  test("offers only No consent briefing when there are no briefings", async () => {
    render(
      <QueryClientProvider client={new QueryClient()}>
        <Router>
          <GameForm />
        </Router>
      </QueryClientProvider>,
    );

    const select = await screen.findByTestId("GameForm-consentBriefingId");
    const options = select.querySelectorAll("option");
    expect(options).toHaveLength(1);
    expect(options[0]).toHaveTextContent("No consent briefing");
    expect(select).toHaveValue("");
  });

  test("keeps the game's briefing as Current briefing when it is not in the list", async () => {
    axiosMock.onGet("/api/consent-briefings").reply(200, [{ id: 9 }]);

    render(
      <QueryClientProvider client={new QueryClient()}>
        <Router>
          <GameForm
            initialGame={{ ...gameFixtures.threeGame[0], consentBriefingId: 8 }}
          />
        </Router>
      </QueryClientProvider>,
    );

    expect(
      await screen.findByRole("option", { name: "9: No title (approved)" }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("option", { name: "Current briefing 8" }),
    ).toBeInTheDocument();
    await waitFor(() =>
      expect(screen.getByTestId("GameForm-consentBriefingId")).toHaveValue("8"),
    );
  });

  test("submits no briefing, without asking, for a game that has none", async () => {
    axiosMock
      .onGet("/api/game/all-health-update-strategies")
      .reply(200, healthUpdateStrategyListFixtures.real);
    axiosMock.onGet("/api/consent-briefings").reply(200, [{ id: 9 }]);
    const confirmSpy = vi.spyOn(window, "confirm").mockReturnValue(true);
    const submitAction = vi.fn();

    render(
      <QueryClientProvider client={new QueryClient()}>
        <Router>
          <GameForm
            initialGame={{
              ...gameFixtures.threeGame[0],
              lastDate: "2022-06-05T15:50:10",
              consentBriefingId: null,
            }}
            submitAction={submitAction}
          />
        </Router>
      </QueryClientProvider>,
    );

    // once the briefings arrive, the form resets the field to the game's
    // briefing, here none
    await screen.findByRole("option", { name: "9: No title (approved)" });
    expect(screen.getByTestId("GameForm-consentBriefingId")).toHaveDisplayValue(
      "No consent briefing",
    );
    fireEvent.click(screen.getByTestId("GameForm-Submit-Button"));

    await waitFor(() => expect(submitAction).toHaveBeenCalled());
    expect(submitAction).toHaveBeenCalledWith(
      expect.objectContaining({ consentBriefingId: null }),
    );
    expect(confirmSpy).not.toHaveBeenCalled();
    confirmSpy.mockRestore();
  });

  test("submits the game's briefing again, without asking, when it is unchanged", async () => {
    axiosMock
      .onGet("/api/game/all-health-update-strategies")
      .reply(200, healthUpdateStrategyListFixtures.real);
    axiosMock
      .onGet("/api/consent-briefings")
      .reply(200, [{ id: 7, content: { title: "Seven" } }]);
    const confirmSpy = vi.spyOn(window, "confirm").mockReturnValue(true);
    const submitAction = vi.fn();

    render(
      <QueryClientProvider client={new QueryClient()}>
        <Router>
          <GameForm
            initialGame={{
              ...gameFixtures.threeGame[0],
              lastDate: "2022-06-05T15:50:10",
              consentBriefingId: 7,
            }}
            submitAction={submitAction}
          />
        </Router>
      </QueryClientProvider>,
    );

    await screen.findByRole("option", { name: "7: Seven (approved)" });
    fireEvent.click(screen.getByTestId("GameForm-Submit-Button"));

    await waitFor(() => expect(submitAction).toHaveBeenCalled());
    expect(submitAction).toHaveBeenCalledWith(
      expect.objectContaining({ consentBriefingId: 7 }),
    );
    expect(confirmSpy).not.toHaveBeenCalled();
    confirmSpy.mockRestore();
  });

  describe("when the consent briefing changes", () => {
    const EDITING_RULE =
      " It cannot be edited while it is in this game, and once a player has decided about it, it stays with this game.";
    const BETA_WARNING =
      " It is in beta test mode: players are told that it is only a test, and their answers cannot be used for research.";

    // Two free briefings, three that this game had one after the other (6 was
    // the last), and one in another game
    const briefings = [
      { id: 3, gameId: null, betaTestMode: false, content: { title: "A" } },
      { id: 4, gameId: null, betaTestMode: true, content: { title: "B" } },
      { id: 5, gameId: 1, attachedAt: "2026-12-01T10:00:00Z" },
      { id: 6, gameId: 1, attachedAt: "2026-12-10T10:00:00Z" },
      { id: 7, gameId: 1, attachedAt: "2026-12-05T10:00:00Z" },
      { id: 8, gameId: 2, attachedAt: "2026-12-20T10:00:00Z" },
    ];
    const submitAction = vi.fn();
    let confirmSpy;

    beforeEach(() => {
      submitAction.mockClear();
      confirmSpy = vi.spyOn(window, "confirm").mockReturnValue(true);
      axiosMock
        .onGet("/api/game/all-health-update-strategies")
        .reply(200, healthUpdateStrategyListFixtures.real);
      axiosMock.onGet("/api/consent-briefings").reply(200, briefings);
    });

    afterEach(() => {
      confirmSpy.mockRestore();
    });

    const renderForm = async (consentBriefingId) => {
      render(
        <QueryClientProvider client={new QueryClient()}>
          <Router>
            <GameForm
              initialGame={{
                ...gameFixtures.threeGame[0],
                id: 1,
                lastDate: "2022-06-05T15:50:10",
                consentBriefingId,
              }}
              submitAction={submitAction}
            />
          </Router>
        </QueryClientProvider>,
      );
      await screen.findByRole("option", { name: "3: A (approved)" });
    };

    const chooseAndSubmit = async (value) => {
      fireEvent.change(screen.getByTestId("GameForm-consentBriefingId"), {
        target: { value },
      });
      fireEvent.click(screen.getByTestId("GameForm-Submit-Button"));
      await waitFor(() => expect(confirmSpy).toHaveBeenCalledTimes(1));
    };

    test("offers the free briefings, and the last one of this game", async () => {
      await renderForm(6);

      const select = screen.getByTestId("GameForm-consentBriefingId");
      expect([...select.options].map((option) => option.value)).toEqual([
        "",
        "3",
        "4",
        "6",
      ]);
      expect(select).toHaveValue("6");
      const help = screen.getByTestId("GameForm-consentBriefingHelp");
      expect(help).toHaveTextContent(
        /^A briefing can be in only one game\. To use the text of one that is in another game, duplicate it first\.$/,
      );
      expect(screen.getByText("duplicate it")).toHaveAttribute(
        "href",
        "/admin/consent-briefings",
      );
    });

    test("offers only the free briefings for a new game", async () => {
      render(
        <QueryClientProvider client={new QueryClient()}>
          <Router>
            <GameForm />
          </Router>
        </QueryClientProvider>,
      );
      await screen.findByRole("option", { name: "3: A (approved)" });

      const select = screen.getByTestId("GameForm-consentBriefingId");
      expect([...select.options].map((option) => option.value)).toEqual([
        "",
        "3",
        "4",
      ]);
      expect(
        screen.getByTestId("GameForm-consentBriefingHelp"),
      ).toHaveTextContent(/^A briefing can be in only one game/);
    });

    // See issue #504: a briefing must have the same owner as its game.
    describe("for an admin, who sees everybody's briefings", () => {
      const owned = briefings.map((briefing) => ({
        ...briefing,
        ownerId: briefing.id === 4 ? 1 : 2,
      }));

      beforeEach(() => {
        axiosMock.resetHistory();
        axiosMock
          .onGet("/api/currentUser")
          .reply(200, apiCurrentUserFixtures.adminUser);
        axiosMock.onGet("/api/consent-briefings").reply(200, owned);
        axiosMock
          .onGet("/api/admin/owners")
          .reply(200, { people: [], courses: {}, games: { 1: 2 } });
      });

      const optionValues = () =>
        [...screen.getByTestId("GameForm-consentBriefingId").options].map(
          (option) => option.value,
        );

      test("offers only the free briefings of the game's owner, and the last one of this game", async () => {
        await renderForm(6);

        await waitFor(() => expect(optionValues()).toEqual(["", "3", "6"]));
        expect(
          screen.getByTestId("GameForm-consentBriefingHelp"),
        ).toHaveTextContent(
          /^Only the briefings of the game's owner can be chosen\. A briefing can be in only one game\./,
        );
      });

      test("without the admin's id, no free briefing is offered", async () => {
        axiosMock.onGet("/api/currentUser").reply(200, {
          roles: [{ authority: "ROLE_ADMIN" }],
        });
        render(
          <QueryClientProvider client={new QueryClient()}>
            <Router>
              <GameForm />
            </Router>
          </QueryClientProvider>,
        );

        await waitFor(() =>
          expect(
            screen.getByTestId("GameForm-consentBriefingHelp"),
          ).toHaveTextContent(/^Only the briefings of the game's owner/),
        );
        expect(optionValues()).toEqual([""]);
      });

      test("a new game belongs to the admin, so only the admin's free briefings are offered", async () => {
        render(
          <QueryClientProvider client={new QueryClient()}>
            <Router>
              <GameForm />
            </Router>
          </QueryClientProvider>,
        );

        expect(
          await screen.findByRole("option", { name: "4: B (beta testing)" }),
        ).toBeInTheDocument();
        await waitFor(() => expect(optionValues()).toEqual(["", "4"]));
        expect(axiosMock.history.get.map(({ url }) => url)).not.toContain(
          "/api/admin/owners",
        );
      });
    });

    // See issue #499: on the Create Game page, an admin chooses the owner.
    describe("when an admin chooses the owner of a new game", () => {
      const owned = briefings.map((briefing) => ({
        ...briefing,
        ownerId: briefing.id === 4 ? 1 : 2,
      }));
      const people = [
        { id: 1, fullName: "Ada Admin", email: "ada@ucsb.edu", canOwn: true },
        {
          id: 2,
          fullName: "Ines Instructor",
          email: "i@ucsb.edu",
          canOwn: true,
        },
        { id: 3, fullName: "Fay Former", email: "f@ucsb.edu", canOwn: false },
      ];

      beforeEach(() => {
        axiosMock.resetHistory();
        axiosMock
          .onGet("/api/currentUser")
          .reply(200, apiCurrentUserFixtures.adminUser);
        axiosMock.onGet("/api/consent-briefings").reply(200, owned);
        // course 1 is Ines's, course 2 has no owner, course 3 is Fay's
        axiosMock
          .onGet("/api/admin/owners")
          .reply(200, { people, courses: { 1: 2, 3: 3 }, games: { 1: 2 } });
        axiosMock.onGet("/api/game/defaults").reply(200, {
          startingBalance: 10000,
          cowPrice: 100,
          purchaseFee: 0,
          sellingFee: 0,
          milkPrice: 1,
          degradationRate: 0.001,
          carryingCapacity: 100,
          capacityPerUser: 10,
        });
      });

      const renderNewGame = async (
        props = { chooseOwner: true },
        address = "/admin/creategame",
      ) => {
        render(
          <QueryClientProvider client={new QueryClient()}>
            <Router initialEntries={[address]}>
              <GameForm submitAction={submitAction} {...props} />
            </Router>
          </QueryClientProvider>,
        );
        await screen.findByRole("option", { name: "4: B (beta testing)" });
      };
      const owner = () => screen.getByTestId("GameForm-ownerId");
      const valuesOf = (select) =>
        [...select.options].map((option) => option.value);
      const briefingSelect = () =>
        screen.getByTestId("GameForm-consentBriefingId");
      const chooseCourse = (value) =>
        fireEvent.change(screen.getByTestId("GameForm-courseId"), {
          target: { value },
        });
      const submit = async () => {
        fireEvent.change(screen.getByTestId("GameForm-name"), {
          target: { value: "Owned game" },
        });
        fireEvent.click(screen.getByTestId("GameForm-Submit-Button"));
        await waitFor(() => expect(submitAction).toHaveBeenCalledTimes(1));
        return submitAction.mock.calls[0][0];
      };

      test("the admin owns it at first, and can choose any instructor or admin", async () => {
        await renderNewGame();

        expect(await screen.findByLabelText("Owner")).toBe(owner());
        expect(valuesOf(owner())).toEqual(["1", "2"]);
        expect(owner()).toHaveValue("1");
        expect(owner()).toHaveDisplayValue("Ada Admin (ada@ucsb.edu)");
        expect(owner()).toBeEnabled();
        expect(screen.getByTestId("GameForm-ownerHelp")).toHaveTextContent(
          /^Only instructors and admins can be chosen\.$/,
        );
        // the briefings follow the owner
        expect(valuesOf(briefingSelect())).toEqual(["", "4"]);

        fireEvent.change(owner(), { target: { value: "2" } });
        expect(owner()).toHaveValue("2");
        expect(valuesOf(briefingSelect())).toEqual(["", "3"]);
        fireEvent.change(briefingSelect(), { target: { value: "3" } });

        expect(await submit()).toMatchObject({
          name: "Owned game",
          ownerId: 2,
          consentBriefingId: 3,
        });
      });

      test("a game in a course has the owner of the course", async () => {
        await renderNewGame();
        await screen.findByLabelText("Owner");
        fireEvent.change(owner(), { target: { value: "1" } });

        chooseCourse("1");
        await waitFor(() => expect(owner()).toHaveValue("2"));
        expect(owner()).toBeDisabled();
        expect(screen.getByTestId("GameForm-ownerHelp")).toHaveTextContent(
          /^A game in a course has the owner of the course\. To choose another owner, choose No Course\.$/,
        );
        expect(valuesOf(briefingSelect())).toEqual(["", "3"]);

        // the owner that the admin chose comes back
        chooseCourse("");
        await waitFor(() => expect(owner()).toHaveValue("1"));
        expect(owner()).toBeEnabled();
        fireEvent.change(owner(), { target: { value: "2" } });
        chooseCourse("1");
        chooseCourse("");
        await waitFor(() => expect(owner()).toHaveValue("2"));

        chooseCourse("1");
        expect(await submit()).toMatchObject({ courseId: 1, ownerId: 2 });
      });

      test("a course with no owner can't give the game one", async () => {
        await renderNewGame();
        await screen.findByLabelText("Owner");

        chooseCourse("2");
        await waitFor(() => expect(owner()).toHaveValue(""));
        expect(owner()).toHaveDisplayValue("The course has no owner");
        expect(valuesOf(owner())).toEqual(["", "1", "2"]);
        expect(valuesOf(briefingSelect())).toEqual([""]);

        // the server says what is wrong
        expect(await submit()).toMatchObject({ courseId: 2, ownerId: null });
      });

      test("in the instructor view, the admin gets only their own courses and briefings, and the game is theirs", async () => {
        await renderNewGame({ chooseOwner: true }, "/instructor/creategame");
        await screen.findByTestId("GameForm-courseId");

        expect(screen.queryByLabelText("Owner")).not.toBeInTheDocument();
        const paramsOf = (url) =>
          axiosMock.history.get
            .filter((request) => request.url === url)
            .map((request) => request.params);
        expect(paramsOf("/api/consent-briefings")).toEqual([{ ownOnly: true }]);
        expect(paramsOf("/api/course/managed")).toEqual([{ ownOnly: true }]);
        expect(paramsOf("/api/admin/owners")).toEqual([]);
        // the server gives only the admin's own briefings
        expect(valuesOf(briefingSelect())).toEqual(["", "3", "4"]);
        const help = screen.getByTestId("GameForm-consentBriefingHelp");
        expect(help).toHaveTextContent(/^A briefing can be in only one game/);
        expect(
          screen.getByRole("link", { name: "duplicate it" }),
        ).toHaveAttribute("href", "/instructor/consent-briefings");

        expect(await submit()).not.toHaveProperty("ownerId");
      });

      test("a course can be chosen before the owners have come", async () => {
        axiosMock.onGet("/api/admin/owners").reply(500);
        await renderNewGame();

        chooseCourse("1");

        expect(screen.queryByLabelText("Owner")).not.toBeInTheDocument();
        // the server says what is wrong, if the course isn't the admin's
        expect(await submit()).toMatchObject({ courseId: 1, ownerId: null });
      });

      test("the owner of a course is shown even if they can no longer own one", async () => {
        await renderNewGame();
        await screen.findByLabelText("Owner");

        chooseCourse("3");
        await waitFor(() => expect(owner()).toHaveValue("3"));
        expect(valuesOf(owner())).toEqual(["1", "2", "3"]);
      });

      test("a briefing of the owner before is taken off, and the form says so", async () => {
        await renderNewGame();
        await screen.findByLabelText("Owner");
        const help = () => screen.getByTestId("GameForm-consentBriefingHelp");
        fireEvent.change(briefingSelect(), { target: { value: "4" } });
        expect(help()).toHaveTextContent(/^Only the briefings/);

        fireEvent.change(owner(), { target: { value: "2" } });

        await waitFor(() => expect(briefingSelect()).toHaveValue(""));
        expect(help()).toHaveTextContent(
          /^The owner changed, so the briefing that you chose was taken off: a game can only get a briefing of its owner\. Only the briefings/,
        );
        fireEvent.change(briefingSelect(), { target: { value: "3" } });
        expect(help()).toHaveTextContent(/^Only the briefings/);
        // a briefing of the owner stays
        chooseCourse("1");
        await waitFor(() => expect(owner()).toBeDisabled());
        expect(briefingSelect()).toHaveValue("3");

        expect(await submit()).toMatchObject({
          ownerId: 2,
          consentBriefingId: 3,
        });
      });

      test("nothing is taken off while nothing is chosen", async () => {
        await renderNewGame();
        await screen.findByLabelText("Owner");

        fireEvent.change(owner(), { target: { value: "2" } });

        expect(
          screen.getByTestId("GameForm-consentBriefingHelp"),
        ).toHaveTextContent(/^Only the briefings/);
      });

      test.each([
        ["an admin without chooseOwner", apiCurrentUserFixtures.adminUser, {}],
        [
          "an instructor",
          apiCurrentUserFixtures.instructorUser,
          { chooseOwner: true },
        ],
      ])("%s can't choose the owner", async (_name, user, props) => {
        axiosMock.onGet("/api/currentUser").reply(200, user);
        await renderNewGame(props);
        await waitFor(() =>
          expect(axiosMock.history.get.map(({ url }) => url)).toContain(
            "/api/currentUser",
          ),
        );

        expect(screen.queryByLabelText("Owner")).not.toBeInTheDocument();
        expect(axiosMock.history.get.map(({ url }) => url)).not.toContain(
          "/api/admin/owners",
        );
        expect(await submit()).not.toHaveProperty("ownerId");
      });

      test("an admin can't choose the owner of a game that exists", async () => {
        render(
          <QueryClientProvider client={new QueryClient()}>
            <Router>
              <GameForm
                initialGame={{ ...gameFixtures.threeGame[0], id: 1 }}
                submitAction={submitAction}
                chooseOwner
              />
            </Router>
          </QueryClientProvider>,
        );
        await screen.findByRole("option", { name: "3: A (approved)" });

        expect(screen.queryByLabelText("Owner")).not.toBeInTheDocument();
      });
    });

    test("an instructor is offered all of their free briefings, without asking who owns the game", async () => {
      axiosMock.resetHistory();
      axiosMock
        .onGet("/api/currentUser")
        .reply(200, apiCurrentUserFixtures.instructorUser);
      axiosMock.onGet("/api/consent-briefings").reply(200, [
        { ...briefings[0], ownerId: 2 },
        { ...briefings[1], ownerId: 2 },
      ]);
      await renderForm(null);
      await waitFor(() =>
        expect(axiosMock.history.get.map(({ url }) => url)).toContain(
          "/api/currentUser",
        ),
      );

      const select = screen.getByTestId("GameForm-consentBriefingId");
      expect([...select.options].map((option) => option.value)).toEqual([
        "",
        "3",
        "4",
      ]);
      expect(axiosMock.history.get.map(({ url }) => url)).not.toContain(
        "/api/admin/owners",
      );
      expect(
        screen.getByTestId("GameForm-consentBriefingHelp"),
      ).toHaveTextContent(/^A briefing can be in only one game/);
    });

    test("a game that has stopped asking can ask again", async () => {
      await renderForm(null);
      expect(
        screen.getByTestId("GameForm-consentBriefingHelp"),
      ).toHaveTextContent(
        /^This game has stopped asking\. To ask again, choose briefing 6\. A briefing can be/,
      );

      await chooseAndSubmit("6");

      expect(confirmSpy).toHaveBeenCalledWith(
        "Players will be asked about this briefing again, except those who have already decided about it. Continue?",
      );
      await waitFor(() =>
        expect(submitAction).toHaveBeenCalledWith(
          expect.objectContaining({ consentBriefingId: 6 }),
        ),
      );
    });

    test.each([
      [
        "a first briefing",
        null,
        "3",
        `Players will be asked about this briefing.${EDITING_RULE} Continue?`,
      ],
      [
        "another briefing",
        6,
        "4",
        `Players will be asked about this briefing instead of the current one, even if they have already answered.${EDITING_RULE}${BETA_WARNING} Continue?`,
      ],
      [
        "no briefing",
        6,
        "",
        "Players will no longer be asked for a decision. If a player has already decided about the current briefing, it stays with this game, and you can choose it again later. Continue?",
      ],
    ])("says what %s means", async (_name, current, value, message) => {
      await renderForm(current);

      await chooseAndSubmit(value);

      expect(confirmSpy).toHaveBeenCalledWith(message);
      await waitFor(() =>
        expect(submitAction).toHaveBeenCalledWith(
          expect.objectContaining({
            consentBriefingId: value === "" ? null : Number(value),
          }),
        ),
      );
    });

    test("does nothing if the change is not confirmed", async () => {
      confirmSpy.mockReturnValue(false);
      await renderForm(6);

      await chooseAndSubmit("3");

      expect(submitAction).not.toHaveBeenCalled();
    });
  });

  test("submits no briefing, without asking, for a game that has none when no briefings are listed", async () => {
    axiosMock
      .onGet("/api/game/all-health-update-strategies")
      .reply(200, healthUpdateStrategyListFixtures.real);
    const confirmSpy = vi.spyOn(window, "confirm").mockReturnValue(true);
    const submitAction = vi.fn();

    render(
      <QueryClientProvider client={new QueryClient()}>
        <Router>
          <GameForm
            initialGame={{
              ...gameFixtures.threeGame[0],
              lastDate: "2022-06-05T15:50:10",
              consentBriefingId: null,
            }}
            submitAction={submitAction}
          />
        </Router>
      </QueryClientProvider>,
    );

    fireEvent.click(await screen.findByTestId("GameForm-Submit-Button"));

    await waitFor(() => expect(submitAction).toHaveBeenCalled());
    expect(submitAction).toHaveBeenCalledWith(
      expect.objectContaining({ consentBriefingId: null }),
    );
    expect(confirmSpy).not.toHaveBeenCalled();
    confirmSpy.mockRestore();
  });

  test("the correct parameters are passed to useBackend", async () => {
    axiosMock
      .onGet("/api/game/all-health-update-strategies")
      .reply(200, healthUpdateStrategyListFixtures.real);

    // https://www.chakshunyu.com/blog/how-to-spy-on-a-named-import-in-jest/
    const useBackendSpy = vi.spyOn(useBackendModule, "useBackend");

    render(
      <QueryClientProvider client={new QueryClient()}>
        <Router>
          <GameForm />
        </Router>
      </QueryClientProvider>,
    );

    await waitFor(() => {
      expect(useBackendSpy).toHaveBeenCalledWith(
        "/api/game/all-health-update-strategies",
        {
          method: "GET",
          url: "/api/game/all-health-update-strategies",
        },
      );
    });
    expect(useBackendSpy).toHaveBeenCalledWith(["/api/consent-briefings", {}], {
      method: "GET",
      url: "/api/consent-briefings",
      params: {},
    });
    useBackendSpy.mockRestore();
  });

  test("populates form fields with default values when initialGame is not provided", async () => {
    const curr = new Date();
    const today = curr.toLocaleDateString("en-CA"); // Canadian english gives YYYY-MM-DD
    const fourMonthsLater = new Date(
      curr.getFullYear(),
      curr.getMonth() + 4,
      curr.getDate(),
    ).toLocaleDateString("en-CA");
    // different from the numbers the form shows before the server answers
    const defaultValuesData = {
      startingBalance: 12345,
      cowPrice: 111,
      purchaseFee: 3,
      sellingFee: 4,
      milkPrice: 2.5,
      degradationRate: 0.005,
      carryingCapacity: 77,
      capacityPerUser: 55,
    };

    vi.spyOn(useBackendModule, "useBackend").mockImplementation((key) => ({
      data:
        key === "/api/game/defaults"
          ? defaultValuesData
          : key[0] === "/api/consent-briefings"
            ? []
            : healthUpdateStrategyListFixtures.real,
    }));

    render(
      <QueryClientProvider client={new QueryClient()}>
        <Router>
          <GameForm />
        </Router>
      </QueryClientProvider>,
    );

    expect(await screen.findByTestId("GameForm-name")).toHaveValue("");
    Object.entries(defaultValuesData).forEach(([field, value]) => {
      expect(screen.getByTestId(`GameForm-${field}`)).toHaveValue(value);
    });
    expect(screen.getByTestId("GameForm-startingDate")).toHaveValue(today);
    expect(screen.getByTestId("GameForm-lastDate")).toHaveValue(
      fourMonthsLater,
    );
  });

  describe("when the server's defaults arrive late", () => {
    const serverDefaults = {
      id: 0,
      name: null,
      startingBalance: 12345,
      cowPrice: 111,
      purchaseFee: 3,
      sellingFee: 4,
      milkPrice: 2.5,
      degradationRate: 0.005,
      carryingCapacity: 77,
      capacityPerUser: 55,
    };
    const fields = [
      "startingBalance",
      "cowPrice",
      "purchaseFee",
      "sellingFee",
      "milkPrice",
      "degradationRate",
      "carryingCapacity",
      "capacityPerUser",
    ];

    let sendDefaults;

    beforeEach(() => {
      vi.restoreAllMocks(); // some tests above replace useBackend
      sendDefaults = undefined;
      axiosMock
        .onGet("/api/game/all-health-update-strategies")
        .reply(200, healthUpdateStrategyListFixtures.real);
      axiosMock.onGet("/api/game/defaults").reply(
        () =>
          new Promise((resolve) => {
            sendDefaults = () => resolve([200, serverDefaults]);
          }),
      );
    });

    const renderForm = async (props) => {
      render(
        <QueryClientProvider client={new QueryClient()}>
          <Router>
            <GameForm {...props} />
          </Router>
        </QueryClientProvider>,
      );
      await screen.findByTestId("belowCapacityHealthUpdateStrategy-select");
      await screen.findByTestId("GameForm-courseId");
      await waitFor(() => expect(sendDefaults).toBeDefined());
    };

    const type = (field, value) =>
      fireEvent.change(screen.getByTestId(`GameForm-${field}`), {
        target: { value },
      });

    it.each(fields)(
      "keeps the %s the admin typed, and fills in the other fields",
      async (typedField) => {
        await renderForm();
        type(typedField, "9");

        await act(async () => sendDefaults());

        const otherFields = fields.filter((field) => field !== typedField);
        await waitFor(() => {
          expect(screen.getByTestId(`GameForm-${otherFields[0]}`)).toHaveValue(
            serverDefaults[otherFields[0]],
          );
        });
        otherFields.forEach((field) => {
          expect(screen.getByTestId(`GameForm-${field}`)).toHaveValue(
            serverDefaults[field],
          );
        });
        expect(screen.getByTestId(`GameForm-${typedField}`)).toHaveValue(9);
      },
    );

    it("submits what the admin chose, the server's defaults, and the untouched fields", async () => {
      const submitAction = vi.fn();
      await renderForm({ submitAction });
      type("name", "My Game");
      type("startingBalance", "9000");
      type("lastDate", "2999-12-31");
      fireEvent.click(screen.getByTestId("GameForm-showChat"));

      await act(async () => sendDefaults());
      await waitFor(() => {
        expect(screen.getByTestId("GameForm-cowPrice")).toHaveValue(111);
      });
      const startingDate = screen.getByTestId("GameForm-startingDate").value;
      fireEvent.click(screen.getByTestId("GameForm-Submit-Button"));

      await waitFor(() => expect(submitAction).toBeCalled());
      expect(submitAction.mock.calls[0][0]).toEqual({
        name: "My Game",
        hidden: false,
        startingBalance: 9000,
        cowPrice: 111,
        purchaseFee: 3,
        sellingFee: 4,
        milkPrice: 2.5,
        degradationRate: 0.005,
        carryingCapacity: 77,
        capacityPerUser: 55,
        startingDate: new Date(startingDate),
        lastDate: new Date("2999-12-31"),
        aboveCapacityHealthUpdateStrategy: "Linear",
        belowCapacityHealthUpdateStrategy: "Linear",
        showChat: true,
        courseId: null,
        consentBriefingId: null,
      });
    });

    it("clears the error on a field that the defaults fill in", async () => {
      await renderForm({ submitAction: vi.fn() });
      fireEvent.click(screen.getByTestId("GameForm-Submit-Button"));
      await screen.findByText("Capacity Per User is required");

      await act(async () => sendDefaults());

      await waitFor(() => {
        expect(
          screen.queryByText("Capacity Per User is required"),
        ).not.toBeInTheDocument();
      });
      expect(screen.getByTestId("GameForm-capacityPerUser")).toHaveValue(55);
    });

    it("does not use the defaults when editing a game", async () => {
      const initialGame = {
        ...gameFixtures.threeGame[0],
        capacityPerUser: 12,
        consentBriefingId: 7,
      };
      await renderForm({ initialGame });

      await act(async () => sendDefaults());

      expect(
        screen.getByRole("option", { name: "Current briefing 7" }),
      ).toBeInTheDocument();
      expect(screen.getByTestId("GameForm-startingBalance")).toHaveValue(
        initialGame.startingBalance,
      );
      expect(screen.getByTestId("GameForm-cowPrice")).toHaveValue(
        initialGame.cowPrice,
      );
      expect(screen.getByTestId("GameForm-capacityPerUser")).toHaveValue(12);
    });
  });
});
