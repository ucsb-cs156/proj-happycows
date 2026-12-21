import React, { useState } from "react";
import UsersSearchForm from "main/components/Users/UsersSearchForm";

export default {
  title: "components/Users/UsersSearchForm",
  component: UsersSearchForm,
};

const Template = () => {
  const [sortField, setSortField] = useState("id");
  const [sortDirection, setSortDirection] = useState("ASC");
  const [pageSize, setPageSize] = useState(20);
  const [search, setSearch] = useState("");
  return (
    <>
      <UsersSearchForm
        sortField={sortField}
        updateSortField={setSortField}
        sortDirection={sortDirection}
        updateSortDirection={setSortDirection}
        pageSize={pageSize}
        updatePageSize={setPageSize}
        updateSearch={setSearch}
      />
      <p>
        Would ask for: sortField={sortField}, sortDirection={sortDirection},
        pageSize={pageSize}, searchString=&quot;{search}&quot;
      </p>
    </>
  );
};

export const Default = Template.bind({});
