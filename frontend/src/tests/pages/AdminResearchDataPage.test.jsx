import {
  fireEvent,
  render,
  screen,
  waitFor,
  within,
} from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "react-query";
import { MemoryRouter, Route, Routes } from "react-router";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import { vi } from "vitest";

import AdminResearchDataPage from "main/pages/AdminResearchDataPage";
import { formatDateTime } from "main/utils/dateUtils";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import gamePlusFixtures from "fixtures/gamePlusFixtures";
import { researchDataFixtures } from "fixtures/researchDataFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";

const mockToast = vi.fn();
vi.mock("react-toastify", async (importOriginal) => ({
  ...(await importOriginal()),
  toast: (x) => mockToast(x),
}));

describe("AdminResearchDataPage", () => {
  const axiosMock = new AxiosMockAdapter(axios);
  const FILES = "/api/admin/research-data/files";
  const LEFT_OUT = "/api/admin/research-data/left-out";
  const MAKE = "/api/admin/research-data/file";
  const MAKE_NAMES = "/api/admin/research-data/names";
  const FILE_NAME = "happycows-research-data-game-3-2026-12-21.zip";
  const NAMES_FILE_NAME =
    "happycows-names-and-participant-numbers-game-3-2026-12-21.csv";
  const gamePlus = {
    ...gamePlusFixtures.threeGamePlus[0],
    game: {
      ...gamePlusFixtures.threeGamePlus[0].game,
      id: 3,
      name: "Chem 123",
      lastDate: "2026-12-05T00:00:00",
    },
  };
  const { files } = researchDataFixtures;

  let clickedLinks;

  beforeEach(() => {
    axiosMock.reset();
    axiosMock.resetHistory();
    mockToast.mockClear();
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.adminUser);
    axiosMock
      .onGet("/api/systemInfo")
      .reply(200, systemInfoFixtures.showingNeither);
    axiosMock
      .onGet("/api/game/plus", { params: { id: "3" } })
      .reply(200, gamePlus);
    axiosMock.onGet(FILES, { params: { gameId: "3" } }).reply(200, []);
    axiosMock.onGet(LEFT_OUT, { params: { gameId: "3" } }).reply(200, 0);

    // jsdom has no object URLs, and cannot download a file
    URL.createObjectURL = vi.fn(() => "blob:research-data");
    clickedLinks = [];
    vi.spyOn(HTMLAnchorElement.prototype, "click").mockImplementation(
      function () {
        clickedLinks.push({ href: this.href, download: this.download });
      },
    );
  });

  afterEach(() => {
    vi.restoreAllMocks();
    delete URL.createObjectURL;
  });

  const renderPage = () => {
    const queryClient = new QueryClient({
      defaultOptions: { queries: { retry: false } },
    });
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter initialEntries={["/admin/researchdata/3"]}>
          <Routes>
            <Route
              path="/admin/researchdata/:gameId"
              element={<AdminResearchDataPage />}
            />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>,
    );
    return queryClient;
  };

  const madeFor = () => screen.getByLabelText("Who is this file for?");
  const fileKind = () =>
    screen.getByLabelText(
      "A file of research data, without names, for researchers (.zip)",
    );
  const namesKind = () =>
    screen.getByLabelText(
      "The list of names and participant numbers, only for admins, to link the homework (.csv)",
    );
  const gradesFinal = () =>
    screen.getByLabelText(
      "The players in this game have been given their final grades.",
    );
  const makeButton = () =>
    screen.getByRole("button", { name: "Make and download" });
  const filesRequests = () =>
    axiosMock.history.get.filter((request) => request.url === FILES);

  const fillInAndSubmit = () => {
    fireEvent.change(madeFor(), { target: { value: "Dr. Storke" } });
    fireEvent.click(gradesFinal());
    fireEvent.click(makeButton());
  };

  const zip = () => new Blob(["zip"], { type: "application/zip" });
  const refusal = (body) => [400, new Blob([body])];

  test("says which game it is about, when a file can be made, and that there are none yet", async () => {
    const queryClient = renderPage();

    // before the game arrives
    expect(
      screen.getByRole("heading", { name: "Research data" }),
    ).toBeInTheDocument();
    expect(
      screen.getByText(
        "You can make a file once the last date of the game has passed and grades are final, so that no one's decision can affect their grade.",
      ),
    ).toBeInTheDocument();
    expect(
      screen.getByText("No files have been made for this game."),
    ).toBeInTheDocument();

    expect(
      await screen.findByRole("heading", { name: "Research data: Chem 123" }),
    ).toBeInTheDocument();
    expect(
      screen.getByText(
        "You can make a file once the last date of the game (2026-12-05) has passed and grades are final, so that no one's decision can affect their grade.",
      ),
    ).toBeInTheDocument();
    expect(
      screen.getByText(
        "Each player in it has a participant number, which is the same in every file for this game. To link the homework of these players to their data, make the list of names and participant numbers. The list is only for admins: do not give it to the researchers, or to the instructor.",
      ),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("group", { name: "What do you want to make?" }),
    ).toContainElement(namesKind());
    expect(fileKind()).toBeChecked();
    expect(namesKind()).not.toBeChecked();
    expect(madeFor()).toHaveValue("");
    expect(madeFor()).toHaveAttribute(
      "placeholder",
      "Such as the name of the researcher, or of their team",
    );
    expect(gradesFinal()).not.toBeChecked();
    // also once it is known that no one is left out
    await waitFor(() =>
      expect(queryClient.isFetching([LEFT_OUT, "3"])).toBe(0),
    );
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
    expect(
      screen.queryByTestId("AdminResearchDataPage-files-header-madeAt"),
    ).not.toBeInTheDocument();
  });

  test("lists the earlier files, and the ones that need replacing", async () => {
    axiosMock.onGet(FILES, { params: { gameId: "3" } }).reply(200, files);
    const queryClient = renderPage();

    const cell = (row, column) =>
      screen.getByTestId(
        `AdminResearchDataPage-files-cell-row-${row}-col-${column}`,
      );
    await screen.findByTestId(
      "AdminResearchDataPage-files-cell-row-0-col-madeAt",
    );
    for (const [column, header] of [
      ["madeAt", "Made"],
      ["kind", "Kind"],
      ["madeFor", "Made for"],
      ["madeBy", "Made by"],
      ["use", "Use"],
      ["playersWhoChangedToNo", "Changed to no since"],
    ]) {
      expect(
        screen.getByTestId(`AdminResearchDataPage-files-header-${column}`),
      ).toHaveTextContent(header);
    }
    expect(cell(0, "kind")).toHaveTextContent("List of names");
    expect(cell(0, "madeFor")).toHaveTextContent(
      "Phill Conrad, to link the homework",
    );
    expect(cell(1, "madeAt")).toHaveTextContent(
      formatDateTime(files[1].madeAt),
    );
    expect(cell(1, "kind")).toHaveTextContent("Research data");
    expect(cell(1, "madeFor")).toHaveTextContent("Dr. Storke");
    expect(cell(1, "madeBy")).toHaveTextContent("Phill Conrad");
    expect(cell(1, "use")).toHaveTextContent(/^Research$/);
    expect(cell(1, "playersWhoChangedToNo")).toHaveTextContent("0 players");
    expect(cell(2, "playersWhoChangedToNo")).toHaveTextContent("2 players");
    expect(cell(3, "use")).toHaveTextContent("Test only, not for research");
    expect(cell(3, "playersWhoChangedToNo")).toHaveTextContent(/^1 player$/);

    const replace = screen.getByTestId("AdminResearchDataPage-replace");
    expect(replace).toHaveTextContent(
      "Some players changed their decision to no after these files were made. For each one, if you have not already done so, make a new one of the same kind for the same people, and ask them to delete the old one.",
    );
    const toReplace = within(replace).getAllByRole("listitem");
    expect(toReplace.map((item) => item.textContent)).toEqual([
      `Research data for The Isla Vista team, made ${formatDateTime(files[2].madeAt)}: 2 players`,
      `Research data for A trial of the download, made ${formatDateTime(files[3].madeAt)}: 1 player`,
    ]);
    expect(
      screen.queryByText("No files have been made for this game."),
    ).not.toBeInTheDocument();

    // Each game has its own data, so one game's page never shows another's.
    await waitFor(() =>
      expect(queryClient.getQueryData(["/api/game/plus?id=3"])).toEqual(
        gamePlus,
      ),
    );
    expect(queryClient.getQueryData([FILES, "3"])).toEqual(files);
  });

  test("says when a list of names needs replacing", async () => {
    axiosMock
      .onGet(FILES, { params: { gameId: "3" } })
      .reply(200, [{ ...files[0], playersWhoChangedToNo: 3 }]);
    renderPage();

    expect(
      await screen.findByTestId("AdminResearchDataPage-replace"),
    ).toContainElement(
      screen.getByText(
        `List of names for Phill Conrad, to link the homework, made ${formatDateTime(files[0].madeAt)}: 3 players`,
      ),
    );
  });

  test("says nothing about replacing files when no one changed to no", async () => {
    axiosMock
      .onGet(FILES, { params: { gameId: "3" } })
      .reply(200, files.slice(0, 2));
    renderPage();

    await screen.findByTestId(
      "AdminResearchDataPage-files-cell-row-0-col-madeAt",
    );
    expect(
      screen.queryByTestId("AdminResearchDataPage-replace"),
    ).not.toBeInTheDocument();
  });

  test.each([
    [1, "1 player agreed only to a test briefing."],
    [4, "4 players agreed only to a test briefing."],
  ])(
    "says that %i left out agreed only to a test",
    async (leftOut, sentence) => {
      axiosMock
        .onGet(LEFT_OUT, { params: { gameId: "3" } })
        .reply(200, leftOut);
      const queryClient = renderPage();

      expect(
        await screen.findByTestId("AdminResearchDataPage-left-out"),
      ).toHaveTextContent(
        `${sentence} The file does not have their data, because this game has an approved briefing.`,
      );
      expect(queryClient.getQueryData([LEFT_OUT, "3"])).toBe(leftOut);
    },
  );

  test("asks who the file is for, and to confirm that grades are final", async () => {
    renderPage();
    expect(madeFor()).not.toHaveClass("is-invalid");
    expect(gradesFinal()).not.toHaveClass("is-invalid");

    fireEvent.change(madeFor(), { target: { value: "   " } });
    fireEvent.click(makeButton());

    expect(
      await screen.findByText("Say who this file is for."),
    ).toBeInTheDocument();
    expect(madeFor()).toHaveClass("is-invalid");
    expect(
      screen.getByText("Confirm that grades are final."),
    ).toBeInTheDocument();
    expect(gradesFinal()).toHaveClass("is-invalid");

    fireEvent.change(madeFor(), { target: { value: "a".repeat(256) } });
    expect(
      await screen.findByText("This can have at most 255 characters."),
    ).toBeInTheDocument();
    fireEvent.change(madeFor(), { target: { value: "a".repeat(255) } });
    await waitFor(() => expect(madeFor()).not.toHaveClass("is-invalid"));
    expect(axiosMock.history.post).toHaveLength(0);
  });

  test("makes a file, downloads it, clears the form and shows it in the list", async () => {
    let sendFile;
    axiosMock.onPost(MAKE).reply(
      () =>
        new Promise((resolve) => {
          sendFile = resolve;
        }),
    );
    renderPage();
    await screen.findByRole("heading", { name: "Research data: Chem 123" });

    fillInAndSubmit();

    expect(
      await screen.findByRole("button", { name: "Making the file…" }),
    ).toBeDisabled();
    await waitFor(() => expect(sendFile).toBeDefined());
    const [request] = axiosMock.history.post;
    expect(request.url).toBe(MAKE);
    expect(request.params).toEqual({
      gameId: "3",
      madeFor: "Dr. Storke",
      gradesFinal: true,
    });
    expect(request.responseType).toBe("blob");

    axiosMock.onGet(FILES, { params: { gameId: "3" } }).reply(200, [files[1]]);
    const blob = zip();
    sendFile([
      200,
      blob,
      { "content-disposition": `attachment; filename=${FILE_NAME}` },
    ]);

    expect(
      await screen.findByTestId(
        "AdminResearchDataPage-files-cell-row-0-col-madeFor",
      ),
    ).toHaveTextContent("Dr. Storke");
    expect(URL.createObjectURL).toHaveBeenCalledWith(blob);
    expect(clickedLinks).toEqual([
      { href: "blob:research-data", download: FILE_NAME },
    ]);
    expect(mockToast).toHaveBeenCalledWith(`Downloaded ${FILE_NAME}`);
    expect(makeButton()).toBeEnabled();
    expect(madeFor()).toHaveValue("");
    expect(gradesFinal()).not.toBeChecked();
  });

  test("makes the list of names, and downloads it", async () => {
    axiosMock.onPost(MAKE_NAMES).reply(200, new Blob(["participant"]), {
      "content-disposition": `attachment; filename=${NAMES_FILE_NAME}`,
    });
    renderPage();
    await screen.findByRole("heading", { name: "Research data: Chem 123" });

    fireEvent.click(namesKind());

    expect(namesKind()).toBeChecked();
    expect(fileKind()).not.toBeChecked();
    expect(madeFor()).toHaveAttribute(
      "placeholder",
      "Such as your own name, or that of the admin who links the homework",
    );
    fillInAndSubmit();

    await waitFor(() =>
      expect(mockToast).toHaveBeenCalledWith(`Downloaded ${NAMES_FILE_NAME}`),
    );
    expect(clickedLinks).toEqual([
      { href: "blob:research-data", download: NAMES_FILE_NAME },
    ]);
    const [request] = axiosMock.history.post;
    expect(request.url).toBe(MAKE_NAMES);
    expect(request.params).toEqual({
      gameId: "3",
      madeFor: "Dr. Storke",
      gradesFinal: true,
    });
    expect(request.responseType).toBe("blob");
    // ready for the file of research data
    expect(fileKind()).toBeChecked();
  });

  test("keeps showing why the backend refused, until the admin tries again", async () => {
    const message =
      'The data for game "Chem 123" can be downloaded only after its last date, 2026-12-05.';
    axiosMock
      .onPost(MAKE)
      .reply(() =>
        refusal(
          JSON.stringify({ type: "ResearchDataRefusedException", message }),
        ),
      );
    renderPage();
    await screen.findByRole("heading", { name: "Research data: Chem 123" });
    const requestsBefore = filesRequests().length;

    fillInAndSubmit();

    expect(await screen.findByRole("alert")).toHaveTextContent(message);
    expect(clickedLinks).toEqual([]);
    expect(mockToast).not.toHaveBeenCalled();
    expect(madeFor()).toHaveValue("Dr. Storke");
    expect(gradesFinal()).toBeChecked();
    expect(filesRequests()).toHaveLength(requestsBefore);

    axiosMock.onPost(MAKE).reply(200, zip(), {
      "content-disposition": `attachment; filename=${FILE_NAME}`,
    });
    fireEvent.click(makeButton());

    await waitFor(() => expect(clickedLinks).toHaveLength(1));
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
  });

  test.each([
    ["the refusal has no message", () => refusal("{}")],
    ["the refusal is not JSON", () => refusal("<html>Bad gateway</html>")],
    ["there is no answer", () => Promise.reject(new Error("Network Error"))],
  ])("asks to try again when %s", async (_case, reply) => {
    axiosMock.onPost(MAKE).reply(reply);
    renderPage();

    fillInAndSubmit();

    expect(await screen.findByRole("alert")).toHaveTextContent(
      /^The file could not be made. Please try again in a moment.$/,
    );
    expect(clickedLinks).toEqual([]);
  });
});
