// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Childwindows.BuildDialogs;

    public class DmeParam {
        private int replicaCount = 3;
        private boolean signedPlacement = true;
        private boolean dataDecorrelation = true;
        private String hashAlgorithm = "CRC-64";
        private int hashBits = 64;

        public int getReplicaCount() { return replicaCount; }
        public void setReplicaCount(int replicaCount) { this.replicaCount = replicaCount; }

        public boolean isSignedPlacement() { return signedPlacement; }
        public void setSignedPlacement(boolean signedPlacement) { this.signedPlacement = signedPlacement; }

        public boolean isDataDecorrelation() { return dataDecorrelation; }
        public void setDataDecorrelation(boolean dataDecorrelation) { this.dataDecorrelation = dataDecorrelation; }

        public String getHashAlgorithm() { return hashAlgorithm; }
        public void setHashAlgorithm(String hashAlgorithm) { this.hashAlgorithm = hashAlgorithm; }

        public int getHashBits() { return hashBits; }
        public void setHashBits(int hashBits) { this.hashBits = hashBits; }
    }