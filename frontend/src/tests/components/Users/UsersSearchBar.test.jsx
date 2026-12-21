import { fireEvent, render, screen } from "@testing-library/react";
import { vi } from "vitest";
import UsersSearchBar, {
  MAX_SEARCH_LENGTH,
} from "main/components/Users/UsersSearchBar";

describe("UsersSearchBar", () => {
  test("searches as the admin types", () => {
    const updateSearch = vi.fn();
    render(<UsersSearchBar updateSearch={updateSearch} />);

    const box = screen.getByLabelText("Search");
    expect(box).toHaveAttribute("type", "search");
    expect(box).toHaveAttribute(
      "placeholder",
      "Part of a name or email address",
    );
    fireEvent.change(box, { target: { value: "gau" } });

    expect(updateSearch).toHaveBeenCalledWith("gau");
    expect(box).toHaveValue("gau");
  });

  test("is limited to 255 characters, and says so at the limit", () => {
    render(<UsersSearchBar updateSearch={vi.fn()} />);
    const box = screen.getByLabelText("Search");
    expect(MAX_SEARCH_LENGTH).toBe(255);
    expect(box).toHaveAttribute("maxLength", "255");

    fireEvent.change(box, { target: { value: "a".repeat(254) } });
    expect(
      screen.queryByTestId("UsersSearch.Search-notice"),
    ).not.toBeInTheDocument();

    fireEvent.change(box, { target: { value: "a".repeat(255) } });
    const notice = screen.getByTestId("UsersSearch.Search-notice");
    expect(notice).toHaveTextContent("Search is limited to 255 characters.");
    expect(notice).toHaveClass("text-danger");
  });
});
