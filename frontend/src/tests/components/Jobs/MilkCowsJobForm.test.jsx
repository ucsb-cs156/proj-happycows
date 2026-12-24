import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { BrowserRouter as Router } from "react-router";
import MilkTheCowsForm from "main/components/Jobs/MilkCowsJobForm";
import { QueryClient, QueryClientProvider } from "react-query";
import AxiosMockAdapter from "axios-mock-adapter";
import axios from "axios";
import gameFixtures from "fixtures/gameFixtures";
import gamePlusFixtures from "fixtures/gamePlusFixtures";
import * as useBackendModule from "main/utils/useBackend";
import { vi } from "vitest";

const mockedNavigate = vi.fn();

vi.mock("react-router", async () => ({
  ...(await vi.importActual("react-router")),
  useNavigate: () => mockedNavigate,
}));

describe("MilkTheCowsForm tests", () => {
  const axiosMock = new AxiosMockAdapter(axios);

  it("user can sucessfully submit the job", async () => {
    const getItemSpy = vi.spyOn(Storage.prototype, "getItem");
    getItemSpy.mockImplementation(() => null);

    const submitAction = vi.fn();
    axiosMock.onGet("/api/game/all").reply(200, gameFixtures.threeGame);

    render(
      <QueryClientProvider client={new QueryClient()}>
        <Router>
          <MilkTheCowsForm submitAction={submitAction} />
        </Router>
      </QueryClientProvider>,
    );

    const gameRadio = await screen.findByTestId("MilkTheCowsForm-game-1");
    expect(gameRadio).toBeInTheDocument();
    fireEvent.click(gameRadio);

    const submitButton = screen.getByTestId("MilkTheCowsForm-Submit-Button");

    expect(submitButton).toBeInTheDocument();

    fireEvent.click(submitButton);

    // assert - check that the console.log was called with the expected message
    await waitFor(() => {
      expect(submitAction).toHaveBeenCalled();
    });

    expect(submitAction).toHaveBeenCalledWith({
      selectedGame: 1,
      selectedGameName: "Anika's Game",
    });
  });

  test("the first item in game array is selected by default", async () => {
    axiosMock.onGet("/api/game/all").reply(200, gameFixtures.threeGame);

    render(
      <QueryClientProvider client={new QueryClient()}>
        <Router>
          <MilkTheCowsForm />
        </Router>
      </QueryClientProvider>,
    );

    const defaultId = 0;
    const testIdForFirstItem = `MilkTheCowsForm-game-${defaultId}`;
    await waitFor(() => {
      expect(screen.getByTestId(testIdForFirstItem)).toBeInTheDocument();
    });

    const game = screen.getByTestId(testIdForFirstItem);
    expect(game).toHaveAttribute("checked", "");
  });

  test("the correct parameters are passed to useBackend", async () => {
    // https://www.chakshunyu.com/blog/how-to-spy-on-a-named-import-in-jest/
    const useBackendSpy = vi.spyOn(useBackendModule, "useBackend");

    render(
      <QueryClientProvider client={new QueryClient()}>
        <Router>
          <MilkTheCowsForm />
        </Router>
      </QueryClientProvider>,
    );

    await waitFor(() => {
      expect(useBackendSpy).toHaveBeenCalledWith(
        ["/api/game/all", {}],
        { url: "/api/game/all", params: {} },
        [],
      );
    });
  });

  test("with ownGamesOnly, offers only the games that the user manages", async () => {
    const submitAction = vi.fn();
    axiosMock.onGet("/api/game/all").reply(200, gameFixtures.threeGame);
    axiosMock
      .onGet("/api/game/managedplus")
      .reply(200, [gamePlusFixtures.threeGamePlus[1]]);

    render(
      <QueryClientProvider client={new QueryClient()}>
        <Router>
          <MilkTheCowsForm submitAction={submitAction} ownGamesOnly={true} />
        </Router>
      </QueryClientProvider>,
    );

    expect(await screen.findByTestId("MilkTheCowsForm-game-2")).toBeChecked();
    expect(screen.getAllByRole("radio")).toHaveLength(1);
    expect(
      screen.queryByTestId("MilkTheCowsForm-game-0"),
    ).not.toBeInTheDocument();
    expect(screen.queryByText("All Games")).not.toBeInTheDocument();
    expect(
      screen.getByText("Milk the cows in one of your games."),
    ).toBeInTheDocument();

    fireEvent.click(screen.getByTestId("MilkTheCowsForm-Submit-Button"));
    await waitFor(() =>
      expect(submitAction).toHaveBeenCalledWith(
        expect.objectContaining({ selectedGame: 2, selectedGameName: "Com2" }),
      ),
    );
  });

  test("with ownGamesOnly, says so when the user manages no games", async () => {
    axiosMock.onGet("/api/game/all").reply(200, gameFixtures.threeGame);
    axiosMock.onGet("/api/game/managedplus").reply(200, []);

    render(
      <QueryClientProvider client={new QueryClient()}>
        <Router>
          <MilkTheCowsForm ownGamesOnly={true} />
        </Router>
      </QueryClientProvider>,
    );

    expect(
      await screen.findByText("There are no games on which to run this job."),
    ).toBeInTheDocument();
    expect(
      screen.queryByTestId("MilkTheCowsForm-Submit-Button"),
    ).not.toBeInTheDocument();
  });

  test("without ownGamesOnly, offers all games even when there are none yet", async () => {
    axiosMock.onGet("/api/game/all").reply(200, []);

    render(
      <QueryClientProvider client={new QueryClient()}>
        <Router>
          <MilkTheCowsForm />
        </Router>
      </QueryClientProvider>,
    );

    expect(await screen.findByTestId("MilkTheCowsForm-game-0")).toBeChecked();
    expect(
      screen.getByText("Milk the cows in a single or all games."),
    ).toBeInTheDocument();
  });
});
