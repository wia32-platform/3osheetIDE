// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Project;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import java.io.IOException;
import java.util.Base64;

public class Base64Deserializer extends JsonDeserializer<String> {
    @Override
    public String deserialize(JsonParser p, DeserializationContext ctxt) 
            throws IOException, JsonProcessingException {
        String encoded = p.getValueAsString();
        if (encoded != null && !encoded.isEmpty()) {
            try {
                byte[] decodedBytes = Base64.getDecoder().decode(encoded);
                return new String(decodedBytes, java.nio.charset.StandardCharsets.UTF_8);
            } catch (IllegalArgumentException e) {
                // If the string is not Base64, return it as is
                return encoded;
            }
        }
        return null;
    }
}