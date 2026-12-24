import React from "react";
import ChatHistoryPage from "main/pages/ChatHistoryPage"; // adjust path if needed
import { useAdminView } from "main/utils/instructorView";

const AdminChatPage = () => {
  // Only admins can put a player on a chat cooldown, and not in the instructor
  // view (#500)
  const canSetCooldown = useAdminView();
  return (
    <ChatHistoryPage
      readOnly={true}
      isAdmin={true}
      canSetCooldown={canSetCooldown}
    />
  );
};

export default AdminChatPage;
