package com.lionsun.guias.dto;

import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.deser.std.StdDeserializer;

/** Rechaza coerciones JSON de fracciones, texto y booleanos a cantidades. */
public class DocenasDeserializer extends StdDeserializer<Integer> {
    public DocenasDeserializer() { super(Integer.class); }
    @Override public Integer deserialize(JsonParser parser, DeserializationContext context) {
        if (!parser.hasToken(JsonToken.VALUE_NUMBER_INT)) {
            return (Integer) context.handleUnexpectedToken(Integer.class, parser);
        }
        return parser.getIntValue();
    }
}
