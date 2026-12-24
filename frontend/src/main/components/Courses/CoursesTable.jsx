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
import { canManageCourses } from "main/utils/currentUser";
import { useAdminView, useViewPath } from "main/utils/instructorView";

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
  // In the instructor view, links stay in it, and there is no Owner column (#500)
  const viewPath = useViewPath();
  const adminView = useAdminView(currentUser);

  const editCallback = (cell) => {
    navigate(viewPath(`/admin/editcourses/${cell.row.values.id}`));
  };

  const manageCallback = (cell) => {
    navigate(viewPath(`/admin/courses/${cell.row.values.id}`));
  };

  const deleteMutation = useBackendMutation(
    cellToAxiosParamsDelete,
    { onSuccess: onDeleteSuccess },
    ["/api/course/managed"],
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

  // Only admins can see and change owners. An instructor sees only the
  // courses that they own.
  const ownerColumn = adminView ? [OWNER_COLUMN] : [];

  const columnsIfCanManage = [
    ...columns,
    ...ownerColumn,
    ButtonColumn("Manage", "secondary", manageCallback, testid),
    ButtonColumn("Edit", "primary", editCallback, testid),
    ButtonColumn("Delete", "danger", deleteCallback, testid),
  ];

  const columnsToDisplay = canManageCourses(currentUser)
    ? columnsIfCanManage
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
      {canManageCourses(currentUser) && coursesModal}
    </>
  );
}
