package com.cargo.dto;

import com.fasterxml.jackson.databind.JsonNode;

public class ReturnBookingRequest {
  private JsonNode kmDriven;
  private JsonNode returnTime;

  public JsonNode getKmDriven() { return kmDriven; }
  public void setKmDriven(JsonNode kmDriven) { this.kmDriven = kmDriven; }
  public JsonNode getReturnTime() { return returnTime; }
  public void setReturnTime(JsonNode returnTime) { this.returnTime = returnTime; }
}
