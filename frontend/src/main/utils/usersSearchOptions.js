// The columns of the users table that the server can sort by (see issue
// #490), named as in the table's headers.
export const SORT_FIELD_LABELS = {
  id: "id",
  email: "Email",
  givenName: "First Name",
  familyName: "Last Name",
  lastOnline: "Last Online",
  admin: "Admin",
  instructor: "Instructor",
  suspended: "Suspended",
};
export const SORT_FIELDS = Object.keys(SORT_FIELD_LABELS);

export const SORT_DIRECTION_LABELS = { ASC: "Ascending", DESC: "Descending" };
export const SORT_DIRECTIONS = Object.keys(SORT_DIRECTION_LABELS);

export const PAGE_SIZES = [20, 50, 100, 200, 500];
