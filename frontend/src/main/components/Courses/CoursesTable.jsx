import React, { useState } from "react";
import Button from "react-bootstrap/Button";
import Modal from "react-bootstrap/Modal";
import OurTable, {
  ButtonColumn,
  HrefButtonColumn,
} from "main/components/OurTable";
import Owner from "main/components/Owners/Owner";
import { useBackendMutation } from "main/utils/useBackend";
import {
  cellToAxiosParamsDelete,
  onDeleteSuccess,
} from "main/utils/courseUtils";
import { useNavigate } from "react-router";
import { hasRole } from "main/utils/currentUser";

// This is outside of the component so that Cell is the same function each time
// the table is drawn. Otherwise, React would replace every Owner each time,
// and the window for changing the owner would close by itself.
const OWNER_COLUMN = {
  Header: "Owner",
  id: "owner",
  Cell: ({ row }) => (
    <Owner kind="course" id={row.original.id} name={row.original.code} />
  ),
};

export default function CoursesTable({
  courses,
  currentUser,
  testid = "CoursesTable",
}) {
  const [showModal, setShowModal] = useState(false);
  const [cellToDelete, setCellToDelete] = useState(null);

  const navigate = useNavigate();

  const editCallback = (cell) => {
    navigate(`/admin/editcourses/${cell.row.values.id}`);
  };

  const manageCallback = (cell) => {
    navigate(`/admin/courses/${cell.row.values.id}`);
  };

  const deleteMutation = useBackendMutation(
    cellToAxiosParamsDelete,
    { onSuccess: onDeleteSuccess },
    ["/api/course/all"],
  );

  const deleteCallback = async (cell) => {
    setCellToDelete(cell);
    setShowModal(true);
  };

  const confirmDelete = async (cell) => {
    deleteMutation.mutate(cell);
    setShowModal(false);
  };

  const columns = [
    {
      Header: "id",
      accessor: "id",
    },
    {
      Header: "Code",
      accessor: "code",
    },
    {
      Header: "Name",
      accessor: "name",
    },
    {
      Header: "Term",
      accessor: "term",
    },
    {
      Header: "School",
      id: "school",
      accessor: (row) => row.school?.displayName ?? "",
    },
  ];

  const columnsIfAdmin = [
    ...columns,
    OWNER_COLUMN,
    ButtonColumn("Manage", "secondary", manageCallback, testid),
    ButtonColumn("Edit", "primary", editCallback, testid),
    ButtonColumn("Delete", "danger", deleteCallback, testid),
  ];

  const columnsToDisplay = hasRole(currentUser, "ROLE_ADMIN")
    ? columnsIfAdmin
    : columns;

  const coursesModal = (
    <Modal
      data-testid="CoursesTable-Modal"
      show={showModal}
      onHide={() => setShowModal(false)}
    >
      <Modal.Header closeButton>
        <Modal.Title>Confirm Deletion</Modal.Title>
      </Modal.Header>
      <Modal.Body>Are you sure you want to delete this course?</Modal.Body>
      <Modal.Footer>
        <Button
          variant="secondary"
          data-testid="CoursesTable-Modal-Cancel"
          onClick={() => setShowModal(false)}
        >
          Keep this Course
        </Button>
        <Button
          variant="danger"
          data-testid="CoursesTable-Modal-Delete"
          onClick={() => confirmDelete(cellToDelete)}
        >
          Permanently Delete
        </Button>
      </Modal.Footer>
    </Modal>
  );

  return (
    <>
      <OurTable data={courses} columns={columnsToDisplay} testid={testid} />
      {hasRole(currentUser, "ROLE_ADMIN") && coursesModal}
    </>
  );
}
