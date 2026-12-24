import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "react-query";
import { MemoryRouter } from "react-router";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import AdminEditGamePage from "main/pages/AdminEditGamePage";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";
import healthUpdateStrategyListFixtures from "../../fixtures/healthUpdateStrategyListFixtures";
import coursesFixtures from "fixtures/coursesFixtures";
import { vi } from "vitest";

const mockToast = vi.fn();
vi.mock("react-toastify", async () => {
  const originalModule = await vi.importActual("react-toastify");
  return {
    __esModule: true,
    ...originalModule,
    toast: (x) => mockToast(x),
  };
});

const mockNavigate = vi.fn();
vi.mock("react-router", async () => {
  const originalModule = await vi.importActual("react-router");
  return {
    __esModule: true,
    ...originalModule,
    useParams: () => ({
      id: 5,
    }),
    Navigate: (x) => {
      mockNavigate(x);
      return null;
    },
  };
});

describe("AdminEditGamePage tests", () => {
  describe("tests where backend is working normally", () => {
    const axiosMock = new AxiosMockAdapter(axios);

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
      axiosMock.onGet("/api/game/defaults").reply(200, {});
      axiosMock
        .onGet("/api/course/managed")
        .reply(200, coursesFixtures.threeCourses);
      axiosMock.onGet("/api/consent-briefings").reply(200, [
        { id: 7, content: { title: "Current briefing" } },
        { id: 8, content: { title: "Replacement briefing" } },
      ]);
      axiosMock.onGet("/api/game", { params: { id: 5 } }).reply(200, {
        id: 5,
        name: "Seths Common",
        startingDate: "2022-03-05",
        lastDate: "2023-03-05",
        startingBalance: 1200,
        cowPrice: 15,
        purchaseFee: 1,
        sellingFee: 2,
        milkPrice: 10,
        degradationRate: 20.3,
        capacityPerUser: 10,
        carryingCapacity: 100,
        showLeaderboard: false,
        showChat: false,
        aboveCapacityHealthUpdateStrategy: "strat1",
        belowCapacityHealthUpdateStrategy: "strat2",
        hidden: false,
        consentBriefingId: 7,
      });
      axiosMock.onPut("/api/game/update").reply(200, {
        id: 5,
        name: "Phill's Game",
        startingDate: "2022-03-07",
        lastDate: "2023-03-07",
        startingBalance: 1400,
        cowPrice: 200,
        purchaseFee: 3,
        sellingFee: 4,
        milkPrice: 5,
        degradationRate: 40.3,
        capacityPerUser: 20,
        carryingCapacity: 200,
        showLeaderboard: false,
        showChat: false,
        aboveCapacityHealthUpdateStrategy: "strat2",
        belowCapacityHealthUpdateStrategy: "strat3",
        hidden: true,
      });
    });

    const queryClient = new QueryClient();

    test("sends a null briefing id when the game has no attachment", async () => {
      axiosMock.reset();
      axiosMock
        .onGet("/api/currentUser")
        .reply(200, apiCurrentUserFixtures.userOnly);
      axiosMock
        .onGet("/api/systemInfo")
        .reply(200, systemInfoFixtures.showingNeither);
      axiosMock
        .onGet("/api/game/all-health-update-strategies")
        .reply(200, healthUpdateStrategyListFixtures.simple);
      axiosMock.onGet("/api/game/defaults").reply(200, {});
      axiosMock
        .onGet("/api/course/managed")
        .reply(200, coursesFixtures.threeCourses);
      axiosMock.onGet("/api/consent-briefings").reply(200, []);
      axiosMock.onGet("/api/game", { params: { id: 5 } }).reply(200, {
        id: 5,
        name: "Game without briefing",
        startingDate: "2022-03-05",
        lastDate: "2023-03-05",
        startingBalance: 1200,
        cowPrice: 15,
        purchaseFee: 1,
        sellingFee: 2,
        milkPrice: 10,
        degradationRate: 20.3,
        capacityPerUser: 10,
        carryingCapacity: 100,
        showLeaderboard: false,
        showChat: false,
        aboveCapacityHealthUpdateStrategy: "strat1",
        belowCapacityHealthUpdateStrategy: "strat2",
        hidden: false,
      });
      axiosMock.onPut("/api/game/update").reply(204);

      render(
        <QueryClientProvider client={queryClient}>
          <MemoryRouter>
            <AdminEditGamePage />
          </MemoryRouter>
        </QueryClientProvider>,
      );

      fireEvent.click(await screen.findByText("Update"));
      await waitFor(() => expect(axiosMock.history.put).toHaveLength(1));
      expect(JSON.parse(axiosMock.history.put[0].data).consentBriefingId).toBe(
        null,
      );
    });
    test("renders without crashing", () => {
      render(
        <QueryClientProvider client={queryClient}>
          <MemoryRouter>
            <AdminEditGamePage />
          </MemoryRouter>
        </QueryClientProvider>,
      );
    });

    test("Is populated with the data provided", async () => {
      render(
        <QueryClientProvider client={queryClient}>
          <MemoryRouter>
            <AdminEditGamePage />
          </MemoryRouter>
        </QueryClientProvider>,
      );

      expect(await screen.findByLabelText(/Game Name/)).toBeInTheDocument();
      await screen.findByRole("option", {
        name: "7: Current briefing (approved)",
      });

      const nameField = screen.getByLabelText(/Game Name/);
      const startingBalanceField = screen.getByLabelText(/Starting Balance/);
      const cowPriceField = screen.getByLabelText(/Cow Price/);
      const purchaseFeeField = screen.getByLabelText(/Purchase Fee/);
      const sellingFeeField = screen.getByLabelText(/Selling Fee/);
      const milkPriceField = screen.getByLabelText(/Milk Price/);
      const startingDateField = screen.getByLabelText(/Starting Date/);
      const lastDateField = screen.getByLabelText(/Last Date/);
      const degradationRateField = screen.getByLabelText(/Degradation Rate/);
      const capacityPerUserField = screen.getByLabelText(/Capacity Per User/);
      const carryingCapacityField = screen.getByLabelText(/Carrying Capacity/);
      const aboveCapacityHealthUpdateStrategyField =
        screen.getByLabelText(/When above capacity/);
      const belowCapacityHealthUpdateStrategyField =
        screen.getByLabelText(/When below capacity/);
      const showChatField = screen.getByLabelText(/Show Chat?\?/);
      const hiddenField = screen.getByLabelText(/Hidden/);

      expect(nameField).toHaveValue("Seths Common");
      expect(startingDateField).toHaveValue("2022-03-05");
      expect(lastDateField).toHaveValue("2023-03-05");
      expect(startingBalanceField).toHaveValue(1200);
      expect(cowPriceField).toHaveValue(15);
      expect(purchaseFeeField).toHaveValue(1);
      expect(sellingFeeField).toHaveValue(2);
      expect(milkPriceField).toHaveValue(10);
      expect(degradationRateField).toHaveValue(20.3);
      expect(capacityPerUserField).toHaveValue(10);
      expect(carryingCapacityField).toHaveValue(100);
      expect(aboveCapacityHealthUpdateStrategyField).toHaveValue("strat1");
      expect(belowCapacityHealthUpdateStrategyField).toHaveValue("strat2");
      expect(showChatField).not.toBeChecked();
      expect(hiddenField).not.toBeChecked();
      expect(screen.getByTestId("GameForm-consentBriefingId")).toHaveValue("7");
    });

    test("in the instructor view, goes back to List Games in that view", async () => {
      render(
        <QueryClientProvider client={new QueryClient()}>
          <MemoryRouter initialEntries={["/instructor/editgame/5"]}>
            <AdminEditGamePage />
          </MemoryRouter>
        </QueryClientProvider>,
      );
      const nameField = await screen.findByLabelText(/Game Name/);
      await waitFor(() => expect(nameField).toHaveValue("Seths Common"));

      fireEvent.change(nameField, { target: { value: "Phill's Game" } });
      fireEvent.click(screen.getByText("Update"));

      await waitFor(() =>
        expect(mockNavigate).toHaveBeenLastCalledWith({
          to: "/instructor/listgamev2?focus=5",
        }),
      );
    });

    test("Changes when you click Update", async () => {
      vi.spyOn(window, "confirm").mockReturnValue(true);
      render(
        <QueryClientProvider client={queryClient}>
          <MemoryRouter>
            <AdminEditGamePage />
          </MemoryRouter>
        </QueryClientProvider>,
      );

      expect(await screen.findByLabelText(/Game Name/)).toBeInTheDocument();

      const nameField = screen.getByLabelText(/Game Name/);
      const startingBalanceField = screen.getByLabelText(/Starting Balance/);
      const cowPriceField = screen.getByLabelText(/Cow Price/);
      const purchaseFeeField = screen.getByLabelText(/Purchase Fee/);
      const sellingFeeField = screen.getByLabelText(/Selling Fee/);
      const milkPriceField = screen.getByLabelText(/Milk Price/);
      const startingDateField = screen.getByLabelText(/Starting Date/);
      const lastDateField = screen.getByLabelText(/Last Date/);
      const degradationRateField = screen.getByLabelText(/Degradation Rate/);
      const capacityPerUserField = screen.getByLabelText(/Capacity Per User/);
      const carryingCapacityField = screen.getByLabelText(/Carrying Capacity/);
      const aboveCapacityHealthUpdateStrategyField =
        screen.getByLabelText(/When above capacity/);
      const belowCapacityHealthUpdateStrategyField =
        screen.getByLabelText(/When below capacity/);
      const showChatField = screen.getByLabelText(/Show Chat?\?/);
      const hiddenField = screen.getByLabelText(/Hidden/);

      expect(nameField).toHaveValue("Seths Common");
      expect(startingDateField).toHaveValue("2022-03-05");
      expect(lastDateField).toHaveValue("2023-03-05");
      expect(startingBalanceField).toHaveValue(1200);
      expect(cowPriceField).toHaveValue(15);
      expect(purchaseFeeField).toHaveValue(1);
      expect(sellingFeeField).toHaveValue(2);
      expect(milkPriceField).toHaveValue(10);
      expect(degradationRateField).toHaveValue(20.3);
      expect(capacityPerUserField).toHaveValue(10);
      expect(carryingCapacityField).toHaveValue(100);
      expect(aboveCapacityHealthUpdateStrategyField).toHaveValue("strat1");
      expect(belowCapacityHealthUpdateStrategyField).toHaveValue("strat2");
      expect(showChatField).not.toBeChecked();
      expect(hiddenField).not.toBeChecked();

      const submitButton = screen.getByText("Update");

      expect(submitButton).toBeInTheDocument();

      fireEvent.change(nameField, { target: { value: "Phill's Game" } });
      fireEvent.change(startingDateField, { target: { value: "2022-03-07" } });
      fireEvent.change(lastDateField, { target: { value: "2023-03-07" } });
      fireEvent.change(startingBalanceField, { target: { value: 1400 } });
      fireEvent.change(cowPriceField, { target: { value: 200 } });
      fireEvent.change(purchaseFeeField, { target: { value: 3 } });
      fireEvent.change(sellingFeeField, { target: { value: 4 } });
      fireEvent.change(milkPriceField, { target: { value: 5 } });
      fireEvent.change(degradationRateField, { target: { value: 40.3 } });
      fireEvent.change(capacityPerUserField, { target: { value: 20 } });
      fireEvent.change(carryingCapacityField, { target: { value: 200 } });
      fireEvent.change(aboveCapacityHealthUpdateStrategyField, {
        target: { value: "strat2" },
      });
      fireEvent.change(belowCapacityHealthUpdateStrategyField, {
        target: { value: "strat3" },
      });
      fireEvent.click(showChatField);
      fireEvent.click(hiddenField);
      fireEvent.change(screen.getByTestId("GameForm-consentBriefingId"), {
        target: { value: "8" },
      });

      fireEvent.click(submitButton);

      await waitFor(() => expect(mockToast).toHaveBeenCalled());
      expect(mockToast).toBeCalledWith(
        "Game Updated - id: 5 name: Phill's Game",
      );
      expect(mockNavigate).toBeCalledWith({
        to: "/admin/listgamev2?focus=5",
      });

      expect(axiosMock.history.put.length).toBe(1); // times called
      expect(axiosMock.history.put[0].params).toEqual({ id: 5 });
      expect(axiosMock.history.put[0].data).toBe(
        JSON.stringify({
          name: "Phill's Game",
          startingBalance: 1400,
          cowPrice: 200,
          purchaseFee: 3,
          sellingFee: 4,
          milkPrice: 5,
          startingDate: "2022-03-07T00:00:00.000Z",
          lastDate: "2023-03-07T00:00:00.000Z",
          degradationRate: 40.3,
          capacityPerUser: 20,
          carryingCapacity: 200,
          aboveCapacityHealthUpdateStrategy: "strat2",
          belowCapacityHealthUpdateStrategy: "strat3",
          // showLeaderboard is no longer editable via this form (it is now
          // managed from the Dashboard page's "Show Dashboard to Students"
          // control), so its original fetched value is preserved unchanged.
          showLeaderboard: false,
          showChat: true,
          hidden: true,
          courseId: null,
          consentBriefingId: 8,
        }),
      ); // posted object
      expect(window.confirm).toHaveBeenCalledWith(
        "Players will be asked about this briefing instead of the current one, even if they have already answered. It cannot be edited while it is in this game, and once a player has decided about it, it stays with this game. Continue?",
      );
      window.confirm.mockRestore();
    });
  });
});
