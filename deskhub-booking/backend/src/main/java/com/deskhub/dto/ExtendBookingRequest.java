package com.deskhub.dto;

import com.fasterxml.jackson.databind.JsonNode;

public class ExtendBookingRequest {
  private JsonNode extraDays;

  public JsonNode getExtraDays() {
    return extraDays;
  }

  public void setExtraDays(JsonNode extraDays) {
    this.extraDays = extraDays;
  }
}
