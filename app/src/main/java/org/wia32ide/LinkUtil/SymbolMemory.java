// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.LinkUtil;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;


final class SymbolMemory {

    /** Half-open interval [start, end). */
    record Range(int start, int end) {
        int length() {
            return end - start;
        }
    }

    static final int DEFAULT_MAX_GAP = 64;

    private SymbolMemory() {
    }

    static boolean isReadable(DebugBuild.Symbol s) {
        return s != null && s.DataType != null && s.size >= 1 && s.size <= s.Value.length
                && s.Address >= 0;
    }

    /** Read ranges: readable symbols only, neighbors closer than maxGap are merged. */
    static List<Range> plan(List<DebugBuild.Symbol> symbols, int maxGap) {
        List<Range> items = new ArrayList<>();
        for (DebugBuild.Symbol s : symbols) {
            if (isReadable(s)) {
                items.add(new Range(s.Address, s.Address + s.size));
            }
        }
        items.sort(Comparator.comparingInt(Range::start));

        List<Range> out = new ArrayList<>();
        Range cur = null;
        for (Range r : items) {
            if (cur == null) {
                cur = r;
            } else if ((long) r.start() - cur.end() <= maxGap) {
                cur = new Range(cur.start(), Math.max(cur.end(), r.end()));
            } else {
                out.add(cur);
                cur = r;
            }
        }
        if (cur != null) {
            out.add(cur);
        }
        return out;
    }


    static void apply(List<DebugBuild.Symbol> symbols, Range range, byte[] image)
    {
        for (DebugBuild.Symbol s : symbols)
        {
            if (!isReadable(s)) {
                continue;
            }
            int off = s.Address - range.start();
            if (off < 0 || off + s.size > image.length) {
                continue;
            }
            byte[] v = new byte[s.Value.length];
            for (int k = 0; k < s.size; k++) {
                v[s.size - 1 - k] = image[off + k];
            }
            s.Value = v;
        }
    }
}
