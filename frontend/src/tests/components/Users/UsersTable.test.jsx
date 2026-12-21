import {
  fireEvent,
  render,
  screen,
  waitFor,
  within,
} from "@testing-library/react";
import UsersTable from "main/components/Users/UsersTable";
import { formatTime } from "main/utils/dateUtils";
import usersFixtures from "fixtures/usersFixtures";
import { vi } from "vitest";

const mockMutate = vi.fn();
const mockMakeInstructor = vi.fn();
const mockRemoveInstructor = vi.fn();

vi.mock("main/utils/users", async () => ({
  useSuspendUser: () => ({ mutate: mockMutate }),
  useRestoreUser: () => ({ mutate: mockMutate }),
  useMakeInstructor: () => ({ mutate: mockMakeInstructor }),
  useRemoveInstructor: () => ({ mutate: mockRemoveInstructor }),
}));

describe("UserTable tests", () => {
  test("renders without crashing for empty table", () => {
    render(<UsersTable users={[]} />);
  });

  test("renders without crashing for three users", () => {
    render(<UsersTable users={usersFixtures.threeUsers} />);
  });

  test("Has the expected colum headers and content", () => {
    render(<UsersTable users={usersFixtures.threeUsers} />);

    const expectedHeaders = [
      "id",
      "First Name",
      "Last Name",
      "Email",
      "Last Online",
      "Admin",
      "Instructor",
      "Suspended",
      "Instructor Role",
    ];
    const expectedFields = [
      "id",
      "givenName",
      "familyName",
      "email",
      "lastOnline",
      "admin",
      "instructor",
      "suspended",
      "instructorRole",
    ];
    const testId = "UsersTable";

    expectedHeaders.forEach((headerText) => {
      const header = screen.getByText(headerText);
      expect(header).toBeInTheDocument();
    });

    expectedFields.forEach((field) => {
      const header = screen.getByTestId(`${testId}-cell-row-0-col-${field}`);
      expect(header).toBeInTheDocument();
    });

    expect(screen.getByTestId(`${testId}-cell-row-0-col-id`)).toHaveTextContent(
      "1",
    );
    expect(
      screen.getByTestId(`${testId}-cell-row-0-col-admin`),
    ).toHaveTextContent("true");
    expect(
      screen.getByTestId(`${testId}-cell-row-0-col-lastOnline`),
    ).toHaveTextContent(formatTime(usersFixtures.threeUsers[0].lastOnline));
    expect(
      screen.getByTestId(`${testId}-cell-row-0-col-suspended`),
    ).toHaveTextContent("false");
    expect(
      screen.getByTestId(`${testId}-cell-row-0-col-Suspend-button`),
    ).toHaveClass("btn-danger");
    expect(
      screen.getByTestId(`${testId}-cell-row-0-col-Restore-button`),
    ).toHaveClass("btn-primary");
    expect(screen.getByTestId(`${testId}-cell-row-1-col-id`)).toHaveTextContent(
      "2",
    );
    expect(
      screen.getByTestId(`${testId}-cell-row-1-col-admin`),
    ).toHaveTextContent("false");
    expect(
      screen.getByTestId(`${testId}-cell-row-2-col-suspended`),
    ).toHaveTextContent("true");
  });

  const manyUsers = Array.from({ length: 25 }, (_, i) => ({
    ...usersFixtures.threeUsers[0],
    id: i + 1,
    email: `user${i + 1}@ucsb.edu`,
  }));

  // The server sends one page of users, so the table shows them all, without
  // page links or a page size of its own (see AdminUsersPage).
  test("shows every user it is given, without page links of its own", () => {
    render(<UsersTable users={manyUsers} />);

    expect(
      screen.getByTestId("UsersTable-cell-row-24-col-id"),
    ).toHaveTextContent("25");
    expect(
      screen.queryByTestId("UsersTable-current-page-button"),
    ).not.toBeInTheDocument();
    expect(screen.queryByLabelText("Page Size")).not.toBeInTheDocument();
  });

  // The server sorts the users, so clicking a header would sort only this page.
  test("clicking a header does not sort the users", () => {
    const users = [
      { ...usersFixtures.threeUsers[0], id: 2, email: "b@ucsb.edu" },
      { ...usersFixtures.threeUsers[1], id: 3, email: "a@ucsb.edu" },
      { ...usersFixtures.threeUsers[2], id: 1, email: "c@ucsb.edu" },
    ];
    render(<UsersTable users={users} />);

    const idsInOrder = () =>
      screen
        .getAllByRole("row")
        .slice(1) // skip header row
        .map((row) => row.querySelector("td").textContent);

    for (const column of [
      "id",
      "givenName",
      "familyName",
      "email",
      "lastOnline",
      "admin",
      "instructor",
      "suspended",
    ]) {
      const header = screen.getByTestId(`UsersTable-header-${column}`);
      fireEvent.click(header);
      fireEvent.click(header);
      expect(idsInOrder()).toEqual(["2", "3", "1"]);
      expect(
        screen.getByTestId(`UsersTable-header-${column}-sort-carets`),
      ).toHaveTextContent("");
    }
  });
});

describe("Modal tests", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  test("Clicking Suspend button opens the modal for suspendUser", async () => {
    render(<UsersTable users={usersFixtures.threeUsers} />);

    await waitFor(() => {
      expect(document.body).not.toHaveClass("modal-open");
    });

    const suspendButtons = screen.getAllByText("Suspend");
    fireEvent.click(suspendButtons[1]);

    await waitFor(() => {
      expect(document.body).toHaveClass("modal-open");
    });

    await waitFor(() => {
      expect(
        screen.getByText(
          "Are you sure you want to suspend " +
            usersFixtures.threeUsers[0].email +
            "?",
        ),
      ).toBeInTheDocument();
    });
  });

  test("Clicking confirm suspend button calls suspendUser", async () => {
    render(<UsersTable users={usersFixtures.threeUsers} />);

    const suspendButtons = screen.getAllByText("Suspend");
    fireEvent.click(suspendButtons[1]);

    await waitFor(() => {
      expect(document.body).toHaveClass("modal-open");
    });

    const confirmSuspendButton = screen.getByText("Confirm Suspend");
    fireEvent.click(confirmSuspendButton);

    await waitFor(() => {
      expect(document.body).not.toHaveClass("modal-open");
    });

    await waitFor(() => {
      expect(mockMutate).toHaveBeenCalled();
    });
  });

  test("Pressing the cancel button on the suspended modal cancels the suspension", async () => {
    render(<UsersTable users={usersFixtures.threeUsers} />);

    const suspendButtons = screen.getAllByText("Suspend");
    fireEvent.click(suspendButtons[1]);

    await waitFor(() => {
      expect(document.body).toHaveClass("modal-open");
    });

    const cancelButton = screen.getByText("Cancel");
    fireEvent.click(cancelButton);

    await waitFor(() => {
      expect(document.body).not.toHaveClass("modal-open");
    });
    expect(mockMutate).not.toHaveBeenCalled();
  });

  test("Pressing the escape key on the suspended modal cancels the suspension", async () => {
    render(<UsersTable users={usersFixtures.threeUsers} />);

    const suspendButtons = screen.getAllByText("Suspend");
    fireEvent.click(suspendButtons[1]);

    await waitFor(() => {
      expect(document.body).toHaveClass("modal-open");
    });
    fireEvent.keyDown(document, {
      key: "Escape",
      code: "Escape",
      keyCode: 27,
      charCode: 27,
    });
    await waitFor(() => {
      expect(document.body).not.toHaveClass("modal-open");
    });

    expect(mockMutate).not.toHaveBeenCalled();
  });

  test("Clicking Restore button opens the modal for restoreUser", async () => {
    render(<UsersTable users={usersFixtures.threeUsers} />);

    await waitFor(() => {
      expect(document.body).not.toHaveClass("modal-open");
    });

    const restoredButtons = screen.getAllByText("Restore");
    fireEvent.click(restoredButtons[1]);

    await waitFor(() => {
      expect(document.body).toHaveClass("modal-open");
    });

    await waitFor(() => {
      expect(
        screen.getByText(
          "Are you sure you want to restore " +
            usersFixtures.threeUsers[0].email +
            "?",
        ),
      ).toBeInTheDocument();
    });
  });

  test("Clicking confirm restore button calls restoreUser", async () => {
    render(<UsersTable users={usersFixtures.threeUsers} />);

    const restoredButtons = screen.getAllByText("Restore");
    fireEvent.click(restoredButtons[1]);

    await waitFor(() => {
      expect(document.body).toHaveClass("modal-open");
    });

    const confirmRestoredButton = screen.getByText("Confirm Restore");
    fireEvent.click(confirmRestoredButton);

    await waitFor(() => {
      expect(document.body).not.toHaveClass("modal-open");
    });

    await waitFor(() => {
      expect(mockMutate).toHaveBeenCalled();
    });
  });

  test("Pressing the cancel button on the suspended modal cancels the restoration", async () => {
    render(<UsersTable users={usersFixtures.threeUsers} />);

    const restoredButtons = screen.getAllByText("Restore");
    fireEvent.click(restoredButtons[1]);

    await waitFor(() => {
      expect(document.body).toHaveClass("modal-open");
    });

    const cancelButton = screen.getByText("Cancel");
    fireEvent.click(cancelButton);

    await waitFor(() => {
      expect(document.body).not.toHaveClass("modal-open");
    });
    expect(mockMutate).not.toHaveBeenCalled();
  });

  test("Pressing the escape key on the restored modal cancels the restoration", async () => {
    render(<UsersTable users={usersFixtures.threeUsers} />);

    const restoredButtons = screen.getAllByText("Restore");
    fireEvent.click(restoredButtons[1]);

    await waitFor(() => {
      expect(document.body).toHaveClass("modal-open");
    });

    fireEvent.keyDown(document, {
      key: "Escape",
      code: "Escape",
      keyCode: 27,
      charCode: 27,
    });
    await waitFor(() => {
      expect(document.body).not.toHaveClass("modal-open");
    });

    expect(mockMutate).not.toHaveBeenCalled();
  });
});

describe("Instructor role tests", () => {
  const testId = "UsersTable";
  // the first user in the fixtures is not an instructor, and the second one is
  const [notInstructor, instructor] = usersFixtures.threeUsers;

  const clickRoleButton = (row) =>
    fireEvent.click(
      screen.getByTestId(`${testId}-cell-row-${row}-col-instructorRole-button`),
    );

  const expectWindowToClose = () =>
    waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());

  beforeEach(() => {
    vi.clearAllMocks();
    render(<UsersTable users={usersFixtures.threeUsers} />);
  });

  test("shows who is an instructor, with a button for the opposite", () => {
    const expected = [
      ["false", "Make Instructor", "btn-primary"],
      ["true", "Remove Instructor", "btn-danger"],
      ["false", "Make Instructor", "btn-primary"],
    ];
    expected.forEach(([isInstructor, label, color], row) => {
      const cell = `${testId}-cell-row-${row}-col`;
      expect(screen.getByTestId(`${cell}-instructor`)).toHaveTextContent(
        isInstructor,
      );
      const button = screen.getByTestId(`${cell}-instructorRole-button`);
      expect(button).toHaveTextContent(label);
      expect(button).toHaveClass(color);
    });
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
  });

  test("makes a user an instructor after the admin confirms", async () => {
    clickRoleButton(0);

    const dialog = await screen.findByRole("dialog");
    expect(within(dialog).getByText("Make Instructor")).toBeInTheDocument();
    expect(
      within(dialog).getByText(
        `Are you sure you want to make ${notInstructor.email} an instructor?`,
      ),
    ).toBeInTheDocument();
    expect(mockMakeInstructor).not.toHaveBeenCalled();

    const confirm = within(dialog).getByText("Confirm Make Instructor");
    expect(confirm).toHaveClass("btn-primary");
    fireEvent.click(confirm);

    await expectWindowToClose();
    expect(mockMakeInstructor).toHaveBeenCalledTimes(1);
    expect(mockMakeInstructor.mock.calls[0][0].row.values.id).toBe(
      notInstructor.id,
    );
    expect(mockRemoveInstructor).not.toHaveBeenCalled();
  });

  test("removes the instructor role after the admin confirms", async () => {
    clickRoleButton(1);

    const dialog = await screen.findByRole("dialog");
    expect(within(dialog).getByText("Remove Instructor")).toBeInTheDocument();
    expect(
      within(dialog).getByText(
        `Are you sure you want to remove the instructor role from ${instructor.email}?`,
      ),
    ).toBeInTheDocument();

    const confirm = within(dialog).getByText("Confirm Remove Instructor");
    expect(confirm).toHaveClass("btn-danger");
    fireEvent.click(confirm);

    await expectWindowToClose();
    expect(mockRemoveInstructor).toHaveBeenCalledTimes(1);
    expect(mockRemoveInstructor.mock.calls[0][0].row.values.id).toBe(
      instructor.id,
    );
    expect(mockMakeInstructor).not.toHaveBeenCalled();
  });

  test.each(["Cancel", "Close"])(
    "%s closes the window without changing anything",
    async (name) => {
      clickRoleButton(0);
      const dialog = await screen.findByRole("dialog");

      fireEvent.click(within(dialog).getByRole("button", { name }));

      await expectWindowToClose();
      expect(mockMakeInstructor).not.toHaveBeenCalled();
      expect(mockRemoveInstructor).not.toHaveBeenCalled();
    },
  );
});
