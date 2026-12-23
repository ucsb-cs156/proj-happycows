import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "react-query";
import { MemoryRouter } from "react-router";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import { vi } from "vitest";
import * as backend from "main/utils/useBackend";
import AdminBannedWordsPage from "main/pages/AdminBannedWordsPage";
import { bannedWordsFixtures } from "fixtures/bannedWordsFixtures";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";

const { mockToast } = vi.hoisted(() => {
  const toast = vi.fn();
  toast.error = vi.fn();
  return { mockToast: toast };
});

vi.mock("react-toastify", async () => {
  const originalModule = await vi.importActual("react-toastify");
  return {
    __esModule: true,
    ...originalModule,
    toast: mockToast,
  };
});

describe("AdminBannedWordsPage tests", () => {
  const axiosMock = new AxiosMockAdapter(axios);
  const endpoint = "/api/admin/bannedwords/all";
  const tableId = "BannedWordsTable";
  const formId = "BannedWordForm";

  const renderPage = () => {
    const queryClient = new QueryClient({
      defaultOptions: { queries: { retry: false } },
    });

    return render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminBannedWordsPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );
  };

  const getCount = (url) =>
    axiosMock.history.get.filter((r) => r.url === url).length;

  beforeEach(() => {
    axiosMock.reset();
    axiosMock.resetHistory();
    mockToast.mockClear();
    mockToast.error.mockClear();

    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.adminUser);
    axiosMock
      .onGet("/api/systemInfo")
      .reply(200, systemInfoFixtures.showingNeither);
  });

  afterAll(() => axiosMock.restore());

  test("uses the correct API configuration and query keys", () => {
    axiosMock.onGet(endpoint).reply(200, []);

    const querySpy = vi.spyOn(backend, "useBackend");
    const mutationSpy = vi.spyOn(backend, "useBackendMutation");

    try {
      renderPage();

      expect(querySpy).toHaveBeenCalledWith(
        [endpoint],
        { method: "GET", url: endpoint },
        [],
      );

      expect(mutationSpy).toHaveBeenCalledTimes(2);
      expect(mutationSpy.mock.calls.map((call) => call[2])).toEqual([
        [endpoint],
        [endpoint],
      ]);

      expect(screen.getByRole("textbox", { name: "Word" })).toHaveValue("");
    } finally {
      querySpy.mockRestore();
      mutationSpy.mockRestore();
    }
  });

  test("shows the heading, description, form, and words from the backend", async () => {
    axiosMock.onGet(endpoint).reply(200, bannedWordsFixtures.threeWords);

    renderPage();

    expect(
      screen.getByRole("heading", { name: "Banned Words" }),
    ).toBeInTheDocument();
    expect(
      screen.getByText(
        "Words and phrases on this list are censored with asterisks in game chat, and sending one puts the sender on a chat cooldown. Words are saved in lowercase.",
      ),
    ).toBeInTheDocument();
    // See issue #498
    expect(screen.getByTestId("AdminBannedWordsPage-shared")).toHaveTextContent(
      /^There is one list for every game\. A word that you add or remove changes the chat in all games, including those of other instructors\.$/,
    );
    expect(screen.getByTestId(`${formId}-word`)).toBeInTheDocument();
    expect(await screen.findByText("darn")).toBeInTheDocument();
    expect(screen.getByText("heck")).toBeInTheDocument();
    expect(
      screen.getByTestId(`${tableId}-cell-row-2-col-word`),
    ).toHaveTextContent("silly goose");
    expect(screen.getAllByRole("button", { name: /^Delete / })).toHaveLength(3);
  });

  test("shows an empty table when there are no words", async () => {
    axiosMock.onGet(endpoint).reply(200, []);

    renderPage();

    await waitFor(() => expect(getCount(endpoint)).toBe(1));

    expect(screen.getByTestId(`${tableId}-header-word`)).toBeInTheDocument();
    expect(
      screen.queryByTestId(`${tableId}-cell-row-0-col-id`),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByRole("button", { name: /^Delete / }),
    ).not.toBeInTheDocument();
  });

  test("adding a word posts it, shows a toast, clears the input, and refreshes the list", async () => {
    axiosMock
      .onGet(endpoint)
      .replyOnce(200, [])
      .onGet(endpoint)
      .reply(200, bannedWordsFixtures.oneWord);
    axiosMock
      .onPost("/api/admin/bannedwords/post")
      .reply(200, { id: 1, word: "darn" });

    renderPage();

    await waitFor(() => expect(getCount(endpoint)).toBe(1));
    await waitFor(() => expect(getCount("/api/systemInfo")).toBe(1));

    const input = screen.getByTestId(`${formId}-word`);
    fireEvent.change(input, { target: { value: "  DARN " } });
    fireEvent.click(screen.getByTestId(`${formId}-submit`));

    await waitFor(() => expect(axiosMock.history.post.length).toBe(1));
    expect(axiosMock.history.post[0].params).toEqual({ word: "  DARN " });
    await waitFor(() =>
      expect(mockToast).toHaveBeenCalledWith(
        '"darn" was added to the banned word list',
      ),
    );
    await waitFor(() => expect(input).toHaveValue(""));
    expect(
      await screen.findByTestId(`${tableId}-cell-row-0-col-word`),
    ).toHaveTextContent("darn");
    // Only the word list is refetched, not every query on the page.
    expect(getCount(endpoint)).toBe(2);
    expect(getCount("/api/systemInfo")).toBe(1);
  });

  test("a duplicate word shows the backend error and keeps the input", async () => {
    axiosMock.onGet(endpoint).reply(200, bannedWordsFixtures.oneWord);
    axiosMock
      .onPost("/api/admin/bannedwords/post")
      .reply(400, { message: "'darn' is already banned" });

    renderPage();

    const input = screen.getByTestId(`${formId}-word`);
    fireEvent.change(input, { target: { value: "darn" } });
    fireEvent.click(screen.getByTestId(`${formId}-submit`));

    await waitFor(() =>
      expect(mockToast.error).toHaveBeenCalledWith("'darn' is already banned"),
    );
    expect(mockToast).not.toHaveBeenCalled();
    expect(input).toHaveValue("darn");
  });

  test("a blank word is rejected client-side without a request", async () => {
    axiosMock.onGet(endpoint).reply(200, []);

    renderPage();

    const input = screen.getByTestId(`${formId}-word`);
    fireEvent.change(input, { target: { value: "   " } });
    fireEvent.click(screen.getByTestId(`${formId}-submit`));

    expect(
      await screen.findByText("Word must not be blank."),
    ).toBeInTheDocument();
    expect(axiosMock.history.post).toHaveLength(0);
    expect(input).toHaveValue("   ");
  });

  test("deleting a word asks for confirmation, sends the id, and shows the backend message", async () => {
    let words = bannedWordsFixtures.threeWords;
    axiosMock.onGet(endpoint).reply(() => [200, words]);
    axiosMock.onDelete("/api/admin/bannedwords").reply((request) => {
      words = words.filter((entry) => entry.id !== request.params.id);
      return [200, { message: "BannedWord with id 1 deleted" }];
    });

    renderPage();

    fireEvent.click(
      await screen.findByTestId(`${tableId}-cell-row-0-col-Delete-button`),
    );
    expect(axiosMock.history.delete).toHaveLength(0);
    fireEvent.click(await screen.findByTestId(`${tableId}-Modal-Delete`));

    await waitFor(() => expect(axiosMock.history.delete.length).toBe(1));
    expect(axiosMock.history.delete[0].params).toEqual({ id: 1 });
    await waitFor(() =>
      expect(mockToast).toHaveBeenCalledWith("BannedWord with id 1 deleted"),
    );
    await waitFor(() =>
      expect(screen.queryByText("darn")).not.toBeInTheDocument(),
    );
    expect(screen.getByText("heck")).toBeInTheDocument();
  });

  test("shows the backend error when deletion fails", async () => {
    axiosMock.onGet(endpoint).reply(200, bannedWordsFixtures.oneWord);
    axiosMock.onDelete("/api/admin/bannedwords").reply(404, {
      message: "Word not found",
    });

    renderPage();

    fireEvent.click(
      await screen.findByTestId(`${tableId}-cell-row-0-col-Delete-button`),
    );
    fireEvent.click(await screen.findByTestId(`${tableId}-Modal-Delete`));

    await waitFor(() => {
      expect(mockToast.error).toHaveBeenCalledWith("Word not found");
    });

    expect(screen.getByText("darn")).toBeInTheDocument();
  });
});
