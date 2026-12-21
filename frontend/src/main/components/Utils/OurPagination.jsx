import React from "react";
import { Pagination } from "react-bootstrap";

// Page links for results that the server sends one page at a time, as in
// proj-courses. Pages are numbered from 1. With more than 7 pages, it shows
// the first and the last page, and the pages near the current one.
export default function OurPagination({
  currentActivePage,
  updateActivePage,
  totalPages,
  testId = "OurPagination",
}) {
  const nextPage = () => {
    // Never below 1: totalPages is 0 when there are no results
    updateActivePage(Math.max(Math.min(currentActivePage + 1, totalPages), 1));
  };
  const prevPage = () => {
    updateActivePage(Math.max(currentActivePage - 1, 1));
  };

  const pageButton = (number) => (
    <Pagination.Item
      key={number}
      active={number === currentActivePage}
      onClick={() => updateActivePage(number)}
      data-testid={`${testId}-${number}`}
    >
      {number}
    </Pagination.Item>
  );

  const ellipsis = (side) => (
    <Pagination.Ellipsis
      // Stryker disable next-line StringLiteral : React keys are not shown
      key={`${side}-ellipsis`}
      data-testid={`${testId}-${side}-ellipsis`}
    />
  );

  const pages = (first, last) =>
    Array.from({ length: last - first + 1 }, (_, i) => pageButton(first + i));

  const items = () => {
    if (totalPages <= 7) {
      return pages(1, totalPages);
    }
    if (currentActivePage < 5) {
      return [...pages(1, 5), ellipsis("right"), pageButton(totalPages)];
    }
    if (currentActivePage > totalPages - 4) {
      return [
        pageButton(1),
        ellipsis("left"),
        ...pages(totalPages - 4, totalPages),
      ];
    }
    return [
      pageButton(1),
      ellipsis("left"),
      ...pages(currentActivePage - 1, currentActivePage + 1),
      ellipsis("right"),
      pageButton(totalPages),
    ];
  };

  return (
    <Pagination>
      <Pagination.Prev onClick={prevPage} data-testid={`${testId}-prev`} />
      {items()}
      <Pagination.Next onClick={nextPage} data-testid={`${testId}-next`} />
    </Pagination>
  );
}
