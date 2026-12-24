import { render, screen, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "react-query";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import BriefingOwner from "main/components/ConsentBriefings/BriefingOwner";
import { ownersFixtures } from "fixtures/ownersFixtures";

describe("BriefingOwner", () => {
  const axiosMock = new AxiosMockAdapter(axios);

  beforeEach(() => {
    axiosMock.reset();
    axiosMock.onGet("/api/admin/owners").reply(200, ownersFixtures.owners);
    axiosMock
      .onGet("/api/game/all")
      .reply(200, [{ id: 12, name: "Chem Cows", consentBriefingId: 7 }]);
  });

  const show = (briefing) =>
    render(
      <QueryClientProvider client={new QueryClient()}>
        <BriefingOwner briefing={briefing} />
      </QueryClientProvider>,
    );

  test("a briefing in a game has the owner of the game, and no button", async () => {
    show({ id: 7, gameId: 12, content: { title: "Study" } });

    expect(await screen.findByTestId("Owner-briefing-7")).toHaveTextContent(
      /^Ines Instructor, the owner of game "Chem Cows"$/,
    );
    expect(screen.queryByRole("button")).not.toBeInTheDocument();
  });

  test.each([
    ["in no game", null],
    ["whose game was deleted", 13],
  ])("a briefing %s can get another owner", async (_name, gameId) => {
    show({ id: 7, gameId, content: { title: "Study" } });

    expect(
      await screen.findByRole("button", {
        name: "Change the owner of Study",
      }),
    ).toBeInTheDocument();
    expect(screen.getByTestId("Owner-briefing-7")).toHaveTextContent(
      /^Ines Instructor$/,
    );
  });

  test("a briefing in no game doesn't wait for the games", async () => {
    axiosMock.onGet("/api/game/all").reply(() => new Promise(() => {}));
    show({ id: 7, gameId: null, content: { title: "Study" } });

    expect(
      await screen.findByRole("button", {
        name: "Change the owner of Study",
      }),
    ).toBeInTheDocument();
  });

  test("a briefing without a title is called by its id", async () => {
    show({ id: 7, gameId: null, content: null });

    expect(
      await screen.findByRole("button", {
        name: "Change the owner of briefing 7",
      }),
    ).toBeInTheDocument();
  });

  test("shows nothing until it is known whether the game exists", async () => {
    axiosMock.onGet("/api/game/all").reply(() => new Promise(() => {}));
    const { container } = show({ id: 7, gameId: 12, content: null });

    await waitFor(() =>
      expect(axiosMock.history.get.map(({ url }) => url)).toContain(
        "/api/game/all",
      ),
    );
    expect(container).toBeEmptyDOMElement();
  });
});
