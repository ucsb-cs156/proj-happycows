import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "react-query";
import { MemoryRouter } from "react-router";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import AdminCreateGamePage from "main/pages/AdminCreateGamePage";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";
import healthUpdateStrategyListFixtures from "../../fixtures/healthUpdateStrategyListFixtures";
import coursesFixtures from "fixtures/coursesFixtures";
import { vi } from "vitest";

const mockedNavigate = vi.fn();
vi.mock("react-router", async () => {
  const originalModule = await vi.importActual("react-router");
  return {
    __esModule: true,
    ...originalModule,
    Navigate: (x) => {
      mockedNavigate(x);
      return null;
    },
  };
});

const mockToast = vi.fn();
vi.mock("react-toastify", async () => {
  const originalModule = await vi.importActual("react-toastify");
  return {
    __esModule: true,
    ...originalModule,
    toast: (x) => mockToast(x),
  };
});

describe("AdminCreateGamePage tests", () => {
  const axiosMock = new AxiosMockAdapter(axios);
  const queryClient = new QueryClient();

  beforeEach(() => {
    axiosMock.reset();
    axiosMock.resetHistory();
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.userOnly);
    axiosMock
      .onGet("/api/systemInfo")
      .reply(200, systemInfoFixtures.showingNeither);

    axiosMock
      .onGet("/api/game/all-health-update-strategies")
      .reply(200, healthUpdateStrategyListFixtures.simple);
    axiosMock.onGet("/api/game/defaults").reply(200, {
      startingBalance: 10000,
      cowPrice: 100,
      purchaseFee: 0,
      sellingFee: 0,
      milkPrice: 1,
      degradationRate: 0.001,
      carryingCapacity: 100,
      capacityPerUser: 50,
    });

    axiosMock
      .onGet("/api/course/managed")
      .reply(200, coursesFixtures.threeCourses);
    axiosMock.onGet("/api/consent-briefings").reply(200, [
      { id: 7, content: { title: "Test briefing" } },
      { id: 9, content: {} },
    ]);
  });

  test("renders without crashing", async () => {
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminCreateGamePage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(await screen.findByText("Create Game")).toBeInTheDocument();
  });

  // See issue #499
  test("an admin can choose the owner of the game", async () => {
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.adminUser);
    axiosMock.onGet("/api/admin/owners").reply(200, {
      people: [
        { id: 1, fullName: "Ada Admin", email: "a@ucsb.edu", canOwn: true },
      ],
      courses: {},
      games: {},
    });

    render(
      <QueryClientProvider client={new QueryClient()}>
        <MemoryRouter>
          <AdminCreateGamePage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(await screen.findByLabelText("Owner")).toHaveDisplayValue(
      "Ada Admin (a@ucsb.edu)",
    );
  });

  test("When you fill in form and click submit, the right things happens", async () => {
    vi.spyOn(window, "confirm").mockReturnValue(true);
    axiosMock.onPost("/api/game/new").reply(200, {
      id: 5,
      name: "My New Game",
      cowPrice: 10,
      milkPrice: 5,
      startingBalance: 500,
      startingDate: "2022-03-05T00:00:00",
      lastDate: "2023-03-05T00:00:00",
      degradationRate: 30.4,
      capacityPerUser: 10,
      carryingCapacity: 25,
      aboveCapacityHealthUpdateStrategy: "strat2",
      belowCapacityHealthUpdateStrategy: "strat3",
      hidden: false,
    });

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminCreateGamePage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(await screen.findByText("Create Game")).toBeInTheDocument();

    const gameNameField = screen.getByLabelText("Game Name");
    const startingBalanceField = screen.getByLabelText("Starting Balance");
    const cowPriceField = screen.getByLabelText("Cow Price");
    const purchaseFeeField = screen.getByLabelText("Purchase Fee");
    const sellingFeeField = screen.getByLabelText("Selling Fee");
    const milkPriceField = screen.getByLabelText("Milk Price");
    const startDateField = screen.getByLabelText("Starting Date");
    const lastDateField = screen.getByLabelText("Last Date");
    const degradationRateField = screen.getByLabelText("Degradation Rate");
    const capacityPerUserField = screen.getByLabelText("Capacity Per User");
    const carryingCapacityField = screen.getByLabelText("Carrying Capacity");
    const aboveCapacityHealthUpdateStrategyField = screen.getByLabelText(
      "When above capacity",
    );
    const belowCapacityHealthUpdateStrategyField = screen.getByLabelText(
      "When below capacity",
    );
    const button = screen.getByTestId("GameForm-Submit-Button");

    fireEvent.change(gameNameField, { target: { value: "My New Game" } });
    fireEvent.change(startingBalanceField, { target: { value: "500" } });
    fireEvent.change(cowPriceField, { target: { value: "10" } });
    fireEvent.change(purchaseFeeField, { target: { value: "1.5" } });
    fireEvent.change(sellingFeeField, { target: { value: "2" } });
    fireEvent.change(milkPriceField, { target: { value: "5" } });
    fireEvent.change(startDateField, { target: { value: "2022-03-05" } });
    fireEvent.change(lastDateField, { target: { value: "2023-03-05" } });
    fireEvent.change(degradationRateField, { target: { value: "30.4" } });
    fireEvent.change(capacityPerUserField, { target: { value: "10" } });
    fireEvent.change(carryingCapacityField, { target: { value: "25" } });

    fireEvent.change(aboveCapacityHealthUpdateStrategyField, {
      target: { value: "strat2" },
    });
    fireEvent.change(belowCapacityHealthUpdateStrategyField, {
      target: { value: "strat3" },
    });
    fireEvent.change(screen.getByTestId("GameForm-consentBriefingId"), {
      target: { value: "7" },
    });
    fireEvent.click(button);

    await waitFor(() => expect(axiosMock.history.post.length).toBe(1));

    // The Date object is initialized from the form without time information. I believe React
    // Query calls toISOString() before stuffing it into the body of the POST request, so the
    // POST contains the suffix .000Z, which Java's LocalDateTime.parse ignores. [1]

    const expectedGame = {
      name: "My New Game",
      hidden: false,
      startingBalance: 500,
      cowPrice: 10,
      purchaseFee: 1.5,
      sellingFee: 2,
      milkPrice: 5,
      degradationRate: 30.4,
      carryingCapacity: 25,
      capacityPerUser: 10,
      startingDate: "2022-03-05T00:00:00.000Z",
      lastDate: "2023-03-05T00:00:00.000Z",
      showChat: false,
      aboveCapacityHealthUpdateStrategy: "strat2",
      belowCapacityHealthUpdateStrategy: "strat3",
      courseId: null,
      consentBriefingId: 7,
    };

    expect(JSON.parse(axiosMock.history.post[0].data)).toEqual(expectedGame);
    expect(window.confirm).toHaveBeenCalledWith(
      "Players will be asked about this briefing. It cannot be edited while it is in this game, and once a player has decided about it, it stays with this game. Continue?",
    );

    expect(mockToast).toBeCalledWith(
      <div>
        Game successfully created!
        <br />
        id: 5
        <br />
        name: My New Game
        <br />
        startDate: 2022-03-05T00:00:00
        <br />
        lastDate: 2023-03-05T00:00:00
        <br />
        cowPrice: 10
        <br />
        capacityPerUser: 10
        <br />
        carryingCapacity: 25
      </div>,
    );

    expect(mockedNavigate).toBeCalledWith({ to: "/" });
    window.confirm.mockRestore();
  });

  test("does not submit when the attachment warning is cancelled", async () => {
    vi.spyOn(window, "confirm").mockReturnValue(false);
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminCreateGamePage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    fireEvent.change(await screen.findByLabelText("Game Name"), {
      target: { value: "No attachment" },
    });
    fireEvent.change(screen.getByTestId("GameForm-consentBriefingId"), {
      target: { value: "7" },
    });
    fireEvent.click(screen.getByTestId("GameForm-Submit-Button"));

    await waitFor(() => expect(window.confirm).toHaveBeenCalled());
    expect(axiosMock.history.post).toHaveLength(0);
    window.confirm.mockRestore();
  });
});
