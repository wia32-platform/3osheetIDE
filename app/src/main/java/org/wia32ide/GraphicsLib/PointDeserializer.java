// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.GraphicsLib;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonNode;
import java.awt.Point;
import java.io.IOException;

public class PointDeserializer extends JsonDeserializer<Point> {
    @Override
    public Point deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
        JsonNode node = p.getCodec().readTree(p);
        
        double x = node.has("x") ? node.get("x").asDouble() : 0.0;
        double y = node.has("y") ? node.get("y").asDouble() : 0.0;
        
        return new Point((int) Math.round(x), (int) Math.round(y));
    }
}
