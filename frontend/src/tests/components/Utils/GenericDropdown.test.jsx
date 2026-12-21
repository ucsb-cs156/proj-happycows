import { fireEvent, render, screen } from "@testing-library/react";
import { vi } from "vitest";
import GenericDropdown from "main/components/Utils/GenericDropdown";

describe("GenericDropdown", () => {
  test("shows the label, the value, and a friendlier name where there is one", () => {
    render(
      <GenericDropdown
        value="givenName"
        values={["id", "givenName"]}
        labels={{ givenName: "First Name" }}
        setValue={vi.fn()}
        controlId="Test.Field"
        label="Sort By"
      />,
    );

    const select = screen.getByLabelText("Sort By");
    expect(select).toHaveValue("givenName");
    expect(screen.getByTestId("Test.Field-option-0")).toHaveTextContent("id");
    expect(screen.getByTestId("Test.Field-option-0")).toHaveValue("id");
    expect(screen.getByTestId("Test.Field-option-1")).toHaveTextContent(
      "First Name",
    );
    expect(screen.getByTestId("Test.Field-option-1")).toHaveValue("givenName");
  });

  test("shows the values themselves when there are no labels", () => {
    render(
      <GenericDropdown
        value="50"
        values={["20", "50"]}
        setValue={vi.fn()}
        controlId="Test.Size"
        label="Page Size"
      />,
    );

    expect(screen.getByTestId("Test.Size-option-1")).toHaveTextContent("50");
    expect(screen.getByLabelText("Page Size")).toHaveValue("50");
  });

  test("calls setValue with the value that is chosen", () => {
    const setValue = vi.fn();
    render(
      <GenericDropdown
        value="id"
        values={["id", "givenName"]}
        labels={{ givenName: "First Name" }}
        setValue={setValue}
        controlId="Test.Field"
        label="Sort By"
      />,
    );

    fireEvent.change(screen.getByLabelText("Sort By"), {
      target: { value: "givenName" },
    });

    expect(setValue).toHaveBeenCalledWith("givenName");
  });
});
