import { fireEvent, render, screen, within } from "@testing-library/react";
import { vi } from "vitest";
import UsersSearchForm from "main/components/Users/UsersSearchForm";

describe("UsersSearchForm", () => {
  const renderForm = (overrides = {}) => {
    const props = {
      sortField: "familyName",
      updateSortField: vi.fn(),
      sortDirection: "DESC",
      updateSortDirection: vi.fn(),
      pageSize: 50,
      updatePageSize: vi.fn(),
      updateSearch: vi.fn(),
      ...overrides,
    };
    render(<UsersSearchForm {...props} />);
    return props;
  };

  const optionTexts = (select) =>
    within(select)
      .getAllByRole("option")
      .map((option) => [option.value, option.textContent]);

  test("shows the choices, named as in the table, with the current ones chosen", () => {
    renderForm();

    const sortBy = screen.getByLabelText("Sort By");
    expect(sortBy).toHaveValue("familyName");
    expect(optionTexts(sortBy)).toEqual([
      ["id", "id"],
      ["email", "Email"],
      ["givenName", "First Name"],
      ["familyName", "Last Name"],
      ["lastOnline", "Last Online"],
      ["admin", "Admin"],
      ["instructor", "Instructor"],
      ["suspended", "Suspended"],
    ]);

    const direction = screen.getByLabelText("Sort Direction");
    expect(direction).toHaveValue("DESC");
    expect(optionTexts(direction)).toEqual([
      ["ASC", "Ascending"],
      ["DESC", "Descending"],
    ]);

    const pageSize = screen.getByLabelText("Page Size");
    expect(pageSize).toHaveValue("50");
    expect(optionTexts(pageSize)).toEqual([
      ["20", "20"],
      ["50", "50"],
      ["100", "100"],
      ["200", "200"],
      ["500", "500"],
    ]);

    expect(screen.getByLabelText("Search")).toHaveValue("");
  });

  test("passes on each choice, and the page size as a number", () => {
    const props = renderForm();

    fireEvent.change(screen.getByLabelText("Sort By"), {
      target: { value: "lastOnline" },
    });
    expect(props.updateSortField).toHaveBeenCalledWith("lastOnline");

    fireEvent.change(screen.getByLabelText("Sort Direction"), {
      target: { value: "ASC" },
    });
    expect(props.updateSortDirection).toHaveBeenCalledWith("ASC");

    fireEvent.change(screen.getByLabelText("Page Size"), {
      target: { value: "200" },
    });
    expect(props.updatePageSize).toHaveBeenCalledWith(200);

    fireEvent.change(screen.getByLabelText("Search"), {
      target: { value: "Conrad" },
    });
    expect(props.updateSearch).toHaveBeenCalledWith("Conrad");
  });
});
