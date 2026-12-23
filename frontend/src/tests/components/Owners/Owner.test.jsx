import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import { QueryClient, QueryClientProvider } from "react-query";
import { toast } from "react-toastify";
import Owner from "main/components/Owners/Owner";
import { ownersFixtures } from "fixtures/ownersFixtures";

describe("Owner tests", () => {
  const axiosMock = new AxiosMockAdapter(axios);
  const { owners } = ownersFixtures;

  beforeEach(() => {
    axiosMock.reset();
    axiosMock.onGet("/api/admin/owners").reply(200, owners);
    axiosMock.onPut("/api/admin/owners/game").reply(200, {});
    axiosMock.onPut("/api/admin/owners/course").reply(200, {});
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  const renderOwner = (props) =>
    render(
      <QueryClientProvider
        client={
          new QueryClient({ defaultOptions: { queries: { retry: false } } })
        }
      >
        <Owner kind="game" id={1} name="Chem Cows" {...props} />
      </QueryClientProvider>,
    );

  const openWindow = async () => {
    fireEvent.click(
      await screen.findByRole("button", {
        name: "Change the owner of Chem Cows",
      }),
    );
    return screen.findByLabelText("Owner of Chem Cows");
  };

  const choose = (select, text) => {
    const { value } = [...select.options].find((option) =>
      option.text.startsWith(text),
    );
    fireEvent.change(select, { target: { value } });
  };

  const saveButton = () => screen.getByRole("button", { name: "Save" });

  const expectWindowToClose = () =>
    waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());

  test("shows the owner's name, with the email address as a tooltip", async () => {
    renderOwner();

    const owner = await screen.findByTestId("Owner-game-1");
    expect(owner).toHaveTextContent(/^Ines Instructor$/);
    expect(owner).toHaveAttribute("title", "ines@ucsb.edu");
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
  });

  test("says when there is no owner", async () => {
    renderOwner({ id: 3 });

    const owner = await screen.findByTestId("Owner-game-3");
    expect(owner).toHaveTextContent(/^None$/);
    expect(owner).not.toHaveAttribute("title");
  });

  test("says when the owner is not an instructor any more", async () => {
    renderOwner({ id: 2 });

    expect(await screen.findByTestId("Owner-game-2")).toHaveTextContent(
      /^Finn Formerly \(not an instructor\)$/,
    );
  });

  test("does not confuse the owner of a course with the owner of a game", async () => {
    axiosMock.onGet("/api/admin/owners").reply(200, {
      ...owners,
      courses: { 1: 1 },
      games: { 1: 2 },
    });
    renderOwner({ kind: "course" });

    expect(await screen.findByTestId("Owner-course-1")).toHaveTextContent(
      "Ada Admin",
    );
  });

  test("changes the owner of a briefing", async () => {
    axiosMock.onPut("/api/admin/owners/briefing").reply(200, {});
    renderOwner({ kind: "briefing", id: 8 });
    expect(await screen.findByTestId("Owner-briefing-8")).toHaveTextContent(
      /^Ada Admin$/,
    );

    choose(await openWindow(), "Ines Instructor");
    fireEvent.click(saveButton());

    await waitFor(() => expect(axiosMock.history.put).toHaveLength(1));
    expect(axiosMock.history.put[0]).toMatchObject({
      url: "/api/admin/owners/briefing",
      params: { briefingId: 8, ownerId: "2" },
    });
  });

  test("the owner of a briefing in a game can't be changed here", async () => {
    renderOwner({ kind: "briefing", id: 7, ownerOf: "Chem Cows" });

    expect(await screen.findByTestId("Owner-briefing-7")).toHaveTextContent(
      /^Ines Instructor, the owner of game "Chem Cows"$/,
    );
    expect(screen.queryByRole("button")).not.toBeInTheDocument();
  });

  test("shows nothing until the owners have loaded", async () => {
    const { container } = renderOwner();
    expect(container).toBeEmptyDOMElement();

    expect(await screen.findByText("Ines Instructor")).toBeInTheDocument();
  });

  test("offers everyone who can be the owner", async () => {
    renderOwner();
    const select = await openWindow();

    expect(screen.getByText("Change Owner")).toBeInTheDocument();
    expect(select).toHaveDisplayValue("Ines Instructor (ines@ucsb.edu)");
    expect([...select.options].map((option) => option.text)).toEqual([
      "Ada Admin (ada@ucsb.edu)",
      "Ines Instructor (ines@ucsb.edu)",
    ]);
  });

  test("also offers an owner who could not be chosen now", async () => {
    renderOwner({ id: 2 });
    const select = await openWindow();

    expect(select).toHaveDisplayValue("Finn Formerly (finn@ucsb.edu)");
  });

  test("changes the owner, and then shows the new one", async () => {
    renderOwner();
    const select = await openWindow();
    axiosMock
      .onGet("/api/admin/owners")
      .reply(200, { ...owners, games: { 1: 1 } });

    choose(select, "Ada Admin");
    fireEvent.click(saveButton());

    expect(await screen.findByText("Ada Admin")).toBeInTheDocument();
    await expectWindowToClose();
    expect(axiosMock.history.put).toHaveLength(1);
    expect(axiosMock.history.put[0]).toMatchObject({
      url: "/api/admin/owners/game",
      params: { gameId: 1, ownerId: "1" },
    });
  });

  test.each([
    [
      "course",
      "Every game in this course, and their consent briefings, will get the same owner.",
    ],
    [
      "game",
      "If this game is in a course, it must have the same owner as the course. The consent briefings of this game will get the same owner.",
    ],
    [
      "briefing",
      "Once this briefing is in a game, it has the owner of the game.",
    ],
  ])("says what the rule is for a %s", async (kind, rule) => {
    renderOwner({ kind });
    await openWindow();

    expect(
      screen.getByText(
        `Only instructors and admins can be chosen. To make somebody an instructor, use the Users page. ${rule}`,
      ),
    ).toBeInTheDocument();
  });

  test("gives an owner to a course that has none", async () => {
    renderOwner({ kind: "course", id: 3 });
    const select = await openWindow();
    expect(select).toHaveDisplayValue("Choose an owner");

    choose(select, "Ines Instructor");
    fireEvent.click(saveButton());

    await waitFor(() => expect(axiosMock.history.put).toHaveLength(1));
    expect(axiosMock.history.put[0]).toMatchObject({
      url: "/api/admin/owners/course",
      params: { courseId: 3, ownerId: "2" },
    });
  });

  test("cannot be saved until somebody is chosen when there is no owner", async () => {
    renderOwner({ id: 3 });
    const select = await openWindow();
    expect(saveButton()).toBeDisabled();

    choose(select, "Ada Admin");
    expect(saveButton()).toBeEnabled();

    choose(select, "Choose an owner");
    expect(saveButton()).toBeDisabled();
  });

  test("can be saved only after choosing somebody else", async () => {
    renderOwner();
    const select = await openWindow();
    expect(saveButton()).toBeDisabled();

    choose(select, "Ada Admin");
    expect(saveButton()).toBeEnabled();

    choose(select, "Ines Instructor");
    expect(saveButton()).toBeDisabled();
  });

  test.each(["Cancel", "Close"])(
    "%s changes nothing, and forgets the choice",
    async (button) => {
      renderOwner();
      choose(await openWindow(), "Ada Admin");
      fireEvent.click(screen.getByRole("button", { name: button }));
      await expectWindowToClose();

      expect(await openWindow()).toHaveDisplayValue(
        "Ines Instructor (ines@ucsb.edu)",
      );
      expect(axiosMock.history.put).toHaveLength(0);
    },
  );

  test("shows the reason when the owner cannot be changed", async () => {
    const toastError = vi.spyOn(toast, "error").mockImplementation(() => {});
    const message = "User with id 1 is not an instructor or an admin";
    axiosMock.onPut("/api/admin/owners/game").reply(400, { message });
    renderOwner();

    choose(await openWindow(), "Ada Admin");
    fireEvent.click(saveButton());

    await waitFor(() => expect(toastError).toHaveBeenCalledWith(message));
    expect(screen.getByTestId("Owner-game-1")).toHaveTextContent(
      "Ines Instructor",
    );
  });

  test("saving does not load the page again", async () => {
    renderOwner();
    choose(await openWindow(), "Ada Admin");

    // fireEvent returns false when the default action was prevented
    expect(fireEvent.submit(saveButton().closest("form"))).toBe(false);
  });
});
