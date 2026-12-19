import React from "react";
import ChatHistoryPage from "main/pages/ChatHistoryPage"; // adjust path if needed
import { hasRole, useCurrentUser } from "main/utils/currentUser";

const AdminChatPage = () => {
  const { data: currentUser } = useCurrentUser();
  return (
    <ChatHistoryPage
      readOnly={true}
      isAdmin={true}
      canSetCooldown={hasRole(currentUser, "ROLE_ADMIN")}
    />
  );
};

export default AdminChatPage;
