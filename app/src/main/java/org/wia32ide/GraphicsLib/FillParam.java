// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.GraphicsLib;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY)
public class FillParam {
    public int Fill;

    public FillParam() {}

    @JsonCreator
    public FillParam(@JsonProperty("Fill") int fill) {
        this.Fill = fill;
    }
}