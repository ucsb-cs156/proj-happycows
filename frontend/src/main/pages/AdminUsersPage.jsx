import React, { useState } from "react";
import BasicLayout from "main/layouts/BasicLayout/BasicLayout";
import UsersTable from "main/components/Users/UsersTable";
import UsersSearchForm from "main/components/Users/UsersSearchForm";
import OurPagination from "main/components/Utils/OurPagination";
import { useBackend } from "main/utils/useBackend";
import useLocalStorage from "main/utils/useLocalStorage";
import usePageSize from "main/utils/usePageSize";
import {
  PAGE_SIZES,
  SORT_DIRECTIONS,
  SORT_FIELDS,
} from "main/utils/usersSearchOptions";

// The server pages, sorts and searches the users, as in proj-courses (see
// issues #490 and #491).
const AdminUsersPage = () => {
  const [selectedPage, setSelectedPage] = useState(1);
  const [searchString, setSearchString] = useState("");
  const [sortField, setSortField] = useLocalStorage(
    "UsersSearch.SortField",
    "id",
    SORT_FIELDS,
  );
  const [sortDirection, setSortDirection] = useLocalStorage(
    "UsersSearch.SortDirection",
    "ASC",
    SORT_DIRECTIONS,
  );
  // The same key as before, so the page size that an admin chose is kept.
  const [pageSize, setPageSize] = usePageSize({
    storageKey: "users-page-size",
    options: PAGE_SIZES,
    defaultPageSize: 20,
  });

  const trimmedSearch = searchString.trim();
  const isSearching = trimmedSearch !== "";
  const url = isSearching ? "/api/admin/users/q" : "/api/admin/users";

  const { data: page } = useBackend(
    // The key starts with "users", so the Suspend, Restore and Instructor Role
    // buttons, which refresh "users", refresh this page of results too.
    [
      "users",
      url,
      trimmedSearch,
      selectedPage,
      pageSize,
      sortField,
      sortDirection,
    ],
    {
      // Stryker disable next-line StringLiteral : GET is the default, so "" is an equivalent mutant
      method: "GET",
      url,
      params: {
        ...(isSearching && { searchString: trimmedSearch }),
        page: selectedPage - 1,
        pageSize,
        sortField,
        sortDirection,
      },
    },
    { content: [], totalPages: 0 },
    // Keeps the table in place while the next results load.
    { keepPreviousData: true },
  );

  // Other results start again on their first page.
  const fromFirstPage = (update) => (value) => {
    update(value);
    setSelectedPage(1);
  };

  return (
    <BasicLayout>
      <h2>Users</h2>
      <UsersSearchForm
        sortField={sortField}
        updateSortField={fromFirstPage(setSortField)}
        sortDirection={sortDirection}
        updateSortDirection={fromFirstPage(setSortDirection)}
        pageSize={pageSize}
        updatePageSize={fromFirstPage(setPageSize)}
        updateSearch={fromFirstPage(setSearchString)}
      />
      <OurPagination
        currentActivePage={selectedPage}
        updateActivePage={setSelectedPage}
        totalPages={page.totalPages}
        testId="AdminUsersPage-pagination"
      />
      <UsersTable users={page.content} />
    </BasicLayout>
  );
};

export default AdminUsersPage;
