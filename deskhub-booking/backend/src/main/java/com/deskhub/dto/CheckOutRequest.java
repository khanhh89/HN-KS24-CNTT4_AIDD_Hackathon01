package com.deskhub.dto;

import com.fasterxml.jackson.databind.JsonNode;

public class CheckOutRequest {
  private JsonNode cardReturned;

  public JsonNode getCardReturned() {
    return cardReturned;
  }

  public void setCardReturned(JsonNode cardReturned) {
    this.cardReturned = cardReturned;
  }
}
