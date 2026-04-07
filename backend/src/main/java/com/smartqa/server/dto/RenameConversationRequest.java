package com.smartqa.server.dto;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

public class RenameConversationRequest {

    @NotBlank
    @Size(max = 200)
    private String title;

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }
}
