import React from "react";
import { Col, Row } from "react-bootstrap";
import GenericDropdown from "main/components/Utils/GenericDropdown";
import UsersSearchBar from "main/components/Users/UsersSearchBar";
import {
  PAGE_SIZES,
  SORT_DIRECTION_LABELS,
  SORT_DIRECTIONS,
  SORT_FIELD_LABELS,
  SORT_FIELDS,
} from "main/utils/usersSearchOptions";

export default function UsersSearchForm({
  sortField,
  updateSortField,
  sortDirection,
  updateSortDirection,
  pageSize,
  updatePageSize,
  updateSearch,
}) {
  return (
    <Row className="mb-3 align-items-end">
      <Col md="auto">
        <GenericDropdown
          value={sortField}
          values={SORT_FIELDS}
          labels={SORT_FIELD_LABELS}
          setValue={updateSortField}
          controlId="UsersSearch.SortField"
          label="Sort By"
        />
      </Col>
      <Col md="auto">
        <GenericDropdown
          value={sortDirection}
          values={SORT_DIRECTIONS}
          labels={SORT_DIRECTION_LABELS}
          setValue={updateSortDirection}
          controlId="UsersSearch.SortDirection"
          label="Sort Direction"
        />
      </Col>
      <Col md="auto">
        <GenericDropdown
          value={String(pageSize)}
          values={PAGE_SIZES.map(String)}
          setValue={(value) => updatePageSize(Number(value))}
          controlId="UsersSearch.PageSize"
          label="Page Size"
        />
      </Col>
      <Col>
        <UsersSearchBar updateSearch={updateSearch} />
      </Col>
    </Row>
  );
}
