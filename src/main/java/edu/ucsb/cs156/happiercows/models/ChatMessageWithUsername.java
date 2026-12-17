package edu.ucsb.cs156.happiercows.models;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import edu.ucsb.cs156.happiercows.entities.ChatMessage;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A chat message and the name of the farmer who wrote it. The chat message's
 * fields are unwrapped, so this is sent like a ChatMessage with one more field.
 *
 * The name comes with the message so that the chat never has to ask for the
 * list of farmers, which has everyone's numbers and is only for admins
 * (see issue #467).
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ChatMessageWithUsername {
    @JsonUnwrapped
    private ChatMessage chatMessage;

    // Left out if the author is not in the game, e.g. because an admin removed them
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String username;
}
