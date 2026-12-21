import { fireEvent, render, screen } from "@testing-library/react";
import { vi } from "vitest";
import OurPagination from "main/components/Utils/OurPagination";

describe("OurPagination", () => {
  const shownPages = () =>
    screen
      .getAllByRole("listitem")
      .map((item) => item.textContent.replace(/\(current\)/, "").trim());

  const renderOn = (currentActivePage, totalPages, testId) => {
    const updateActivePage = vi.fn();
    render(
      <OurPagination
        currentActivePage={currentActivePage}
        updateActivePage={updateActivePage}
        totalPages={totalPages}
        {...(testId && { testId })}
      />,
    );
    return updateActivePage;
  };

  test("with up to 7 pages, shows them all and marks the current one", () => {
    renderOn(2, 7);

    expect(shownPages()).toEqual([
      "‹Previous",
      "1",
      "2",
      "3",
      "4",
      "5",
      "6",
      "7",
      "›Next",
    ]);
    expect(screen.getByTestId("OurPagination-2").closest("li")).toHaveClass(
      "active",
    );
    expect(screen.getByTestId("OurPagination-3").closest("li")).not.toHaveClass(
      "active",
    );
  });

  test("with no pages, shows only Previous and Next, and both stay on page 1", () => {
    const updateActivePage = renderOn(1, 0);

    expect(shownPages()).toEqual(["‹Previous", "›Next"]);
    fireEvent.click(screen.getByTestId("OurPagination-next"));
    expect(updateActivePage).toHaveBeenLastCalledWith(1);
    fireEvent.click(screen.getByTestId("OurPagination-prev"));
    expect(updateActivePage).toHaveBeenLastCalledWith(1);
  });

  test("near the start of many pages, shows the first five and the last", () => {
    renderOn(4, 20);

    expect(shownPages()).toEqual([
      "‹Previous",
      "1",
      "2",
      "3",
      "4",
      "5",
      "…More",
      "20",
      "›Next",
    ]);
    expect(
      screen.getByTestId("OurPagination-right-ellipsis"),
    ).toBeInTheDocument();
  });

  test("in the middle of many pages, shows the first, the neighbors and the last", () => {
    renderOn(5, 20);

    expect(shownPages()).toEqual([
      "‹Previous",
      "1",
      "…More",
      "4",
      "5",
      "6",
      "…More",
      "20",
      "›Next",
    ]);
    expect(
      screen.getByTestId("OurPagination-left-ellipsis"),
    ).toBeInTheDocument();
    expect(
      screen.getByTestId("OurPagination-right-ellipsis"),
    ).toBeInTheDocument();
  });

  test("at the last page that is still in the middle", () => {
    renderOn(16, 20);

    expect(shownPages()).toEqual([
      "‹Previous",
      "1",
      "…More",
      "15",
      "16",
      "17",
      "…More",
      "20",
      "›Next",
    ]);
  });

  test("near the end of many pages, shows the first and the last five", () => {
    renderOn(17, 20);

    expect(shownPages()).toEqual([
      "‹Previous",
      "1",
      "…More",
      "16",
      "17",
      "18",
      "19",
      "20",
      "›Next",
    ]);
    expect(
      screen.getByTestId("OurPagination-left-ellipsis"),
    ).toBeInTheDocument();
  });

  test("with 8 pages, the first page that has an ellipsis", () => {
    renderOn(1, 8);

    expect(shownPages()).toEqual([
      "‹Previous",
      "1",
      "2",
      "3",
      "4",
      "5",
      "…More",
      "8",
      "›Next",
    ]);
  });

  test("clicking a page, Previous or Next goes to that page", () => {
    const updateActivePage = renderOn(5, 20);

    fireEvent.click(screen.getByTestId("OurPagination-20"));
    expect(updateActivePage).toHaveBeenLastCalledWith(20);
    fireEvent.click(screen.getByTestId("OurPagination-prev"));
    expect(updateActivePage).toHaveBeenLastCalledWith(4);
    fireEvent.click(screen.getByTestId("OurPagination-next"));
    expect(updateActivePage).toHaveBeenLastCalledWith(6);
  });

  test("Previous stays on the first page, and Next on the last", () => {
    const first = renderOn(1, 3, "First");
    fireEvent.click(screen.getByTestId("First-prev"));
    expect(first).toHaveBeenLastCalledWith(1);

    const last = renderOn(3, 3, "Last");
    fireEvent.click(screen.getByTestId("Last-next"));
    expect(last).toHaveBeenLastCalledWith(3);
  });
});
