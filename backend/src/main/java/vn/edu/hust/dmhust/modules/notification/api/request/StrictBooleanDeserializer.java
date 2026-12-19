package vn.edu.hust.dmhust.modules.notification.api.request;

import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

/**
 * Reads only a JSON {@code true} or {@code false}. Jackson's default coercion would also take
 * {@code 0}, {@code 1} or {@code "true"}; contracts/http-api.md §1 answers a non-boolean value with
 * 400 {@code VALIDATION_FAILED}.
 */
public final class StrictBooleanDeserializer extends ValueDeserializer<Boolean> {

  @Override
  public Boolean deserialize(JsonParser parser, DeserializationContext context) {
    JsonToken token = parser.currentToken();
    if (token == JsonToken.VALUE_TRUE) {
      return Boolean.TRUE;
    }
    if (token == JsonToken.VALUE_FALSE) {
      return Boolean.FALSE;
    }
    return (Boolean) context.handleUnexpectedToken(Boolean.class, parser);
  }
}
