// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Models;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.wia32ide.System.StartOpenSystem.LD_Unit;

public class LD_UnitGrouper {

    public LD_UnitGrouper() {
    }

    public static List<List<LD_Unit>> groupByGroupField(List<LD_Unit> ldUnits) {
        if (ldUnits == null) {
            return new ArrayList<>(); 
        }

        Map<String, List<LD_Unit>> groupedMap = ldUnits.stream()
            // Units without a Group (SRG, BST, NXB, BND...) are service blocks used only by the code generator:
            // they have no button and must not get a tab of their own.
            .filter(ldUnit -> ldUnit != null && ldUnit.Group != null && !ldUnit.Group.isBlank())
            .collect(Collectors.groupingBy(ldUnit -> ldUnit.Group));
        
        return new ArrayList<>(groupedMap.values());
    }
}