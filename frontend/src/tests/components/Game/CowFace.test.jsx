import { render, screen } from "@testing-library/react";
import CowFace from "main/components/Game/CowFace";

describe("CowFace", () => {
  test.each([
    [98, "CowFace-Smiling", "Smiling cow"],
    [60, "CowFace-Neutral", "Cow with a straight face"],
    [30, "CowFace-Frowning", "Frowning cow"],
    [10, "CowFace-Dead", "Cow with x's for eyes"],
  ])("at health %p shows %s", (health, picture, alt) => {
    render(<CowFace health={health} size={48} />);
    const img = screen.getByRole("img", { name: alt });
    expect(img.getAttribute("src")).toContain(picture);
    expect(img).toHaveAttribute("data-testid", "CowFace");
  });

  test("has the size it is given, with a border, and does not shrink", () => {
    render(<CowFace health={80} size={32} testid="herd-cow" />);
    const img = screen.getByTestId("herd-cow");
    expect(img).toHaveAttribute("width", "32");
    expect(img).toHaveAttribute("height", "32");
    expect(img).toHaveClass("rounded", "border", "flex-shrink-0");
  });

  test.each([[undefined], [null], ["abc"]])(
    "shows nothing when the health %p is not known",
    (health) => {
      const { container } = render(<CowFace health={health} size={48} />);
      expect(container).toBeEmptyDOMElement();
    },
  );
});
