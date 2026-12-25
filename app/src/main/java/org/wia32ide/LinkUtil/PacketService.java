// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.LinkUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds 64-byte frames for communication with STM32.
 *
 * Frame format:
 *   [0]      opcode
 *   [1..4]   start address (big-endian)
 *   [5..8]   end address   (big-endian)
 *   [9..61]  payload, 53 bytes (zero padded)
 *   [62..63] CRC16 Modbus (little-endian: low byte first)
 *
 * The CRC covers the first 62 bytes and must match HW_CRC16_Modbus()
 * on the STM32 side.
 */
public class PacketService {


    public static final int TOTAL_PACKET_SIZE = 64;
    public static final int PAYLOAD_SIZE      = 53;
    public static final int HEADER_SIZE       = 9;   // opcode + start + end
    public static final int CRC_OFFSET        = 62;  // CRC  [62..63]


    public static final byte OP_PROGRAM    = (byte) 0xFF;

    /**
     * Firmware metadata, the FIRST frame of an OP_PROGRAM session.
     * Carries the image size; STM32 uses it instead of SIZE_MEMORY
     * when writing to flash and loading into RAM.
     */
    public static final byte OP_PROGRAM_META = (byte) 0xFE;

    public static final byte OP_DEBUG      = (byte) 0xAA;

    public static final byte OP_STEP       = (byte) 0xBB;

    public static final byte OP_BREAKPOINT = (byte) 0xCC;

    public static final byte OP_REQ_VAR    = (byte) 0xDD;

    /**
     * Erase the program (bytecode image) from device Flash, "virtual firmware".
     * Frame without parameters: [0]=0xF0, the rest 0, CRC16. Codes >= 0xAA are the WIA protocol
     * (lower ones are Modbus), so 0xF0 does not overlap with Modbus addresses.
     * Reply: ACK (0x06 0x00) after erasing, or NACK + error code.
     */
    public static final byte OP_ERASE      = (byte) 0xF0;

    /**
     * Write bytes at an address: STM32 copies the payload as is to memory at the address.
     * Frame: [0]=0xEE, [1..4]=address, [5..8]=byte count (uint32 BE), [9..]=data.
     */
    public static final byte OP_SET_VAR    = (byte) 0xEE;


    /**
     * Code following ACK when STM32 sends data:
     * after "0x06 0xDD" come exactly TOTAL_PACKET_SIZE bytes of a data frame.
     */
    public static final int RSP_DATA_MARKER = 0xDD;

    public static final byte RSP_ACK  = (byte) 0x06;
    public static final byte RSP_NACK = (byte) 0x15;


    public static final int ERR_NONE    = 0x00;
    public static final int ERR_CRC     = 0x01;
    public static final int ERR_RANGE   = 0x02;
    public static final int ERR_OPCODE  = 0x03;
    public static final int ERR_FLASH   = 0x04;
    public static final int ERR_SESSION = 0x05;

    private PacketService() {
   
    }


    /**
     * META: [9..12]=imageSize, [13..16]=roEnd, [17..20]=ramNeed (uint32 BE).
     * roEnd is mandatory: code/constants stay in Flash, data is copied to SRAM.
     */
    public static byte[] buildProgramMetaPacket(int imageSize, int roEnd, int ramNeed) {
        if (imageSize <= 0 || roEnd <= 0 || (roEnd & 3) != 0 || roEnd > imageSize
                || ramNeed < 0) {
            throw new IllegalArgumentException("invalid image metadata: size=" + imageSize
                    + ", roEnd=" + roEnd + ", ramNeed=" + ramNeed);
        }
        byte[] extra = new byte[12];
        putInt(extra, 0, imageSize);
        putInt(extra, 4, roEnd);
        putInt(extra, 8, ramNeed);
        return buildControlPacket(OP_PROGRAM_META, 0, extra);
    }

    /** Frame of the "erase program" command (OP_ERASE): no parameters. */
    public static byte[] buildErasePacket() {
        return buildControlPacket(OP_ERASE, 0, null);
    }

    /**
     * Memory range request frame (OP_REQ_VAR).
     *
     *   [0]      0xDD
     *   [1..4]   start address, uint32 big-endian
     *   [5..8]   end address (exclusive), uint32 big-endian
     *   [9..61]  0
     *   [62..63] CRC16
     */
    public static byte[] buildRangePacket(byte opCode, int startAddr, int endAddr) {
        byte[] packet = new byte[TOTAL_PACKET_SIZE];
        packet[0] = opCode;
        putInt(packet, 1, startAddr);
        putInt(packet, 5, endAddr);
        int crc = crc16Modbus(packet, 0, CRC_OFFSET);
        packet[62] = (byte)  (crc       & 0xFF);
        packet[63] = (byte) ((crc >> 8) & 0xFF);
        return packet;
    }

    /**
     * Memory write frame (OP_SET_VAR).
     *
     *   [0]      0xEE
     *   [1..4]   address, uint32 big-endian
     *   [5..8]   byte count, uint32 big-endian (1..PAYLOAD_SIZE)
     *   [9..]    count data bytes (copied to memory as is), the rest 0
     *   [62..63] CRC16
     */
    public static byte[] buildWritePacket(int address, byte[] data) {
        if (data == null || data.length == 0 || data.length > PAYLOAD_SIZE) {
            throw new IllegalArgumentException("data length must be 1.." + PAYLOAD_SIZE
                    + ", got " + (data == null ? 0 : data.length));
        }
        byte[] packet = new byte[TOTAL_PACKET_SIZE];
        packet[0] = OP_SET_VAR;
        putInt(packet, 1, address);
        putInt(packet, 5, data.length);
        System.arraycopy(data, 0, packet, HEADER_SIZE, data.length);
        int crc = crc16Modbus(packet, 0, CRC_OFFSET);
        packet[62] = (byte)  (crc       & 0xFF);
        packet[63] = (byte) ((crc >> 8) & 0xFF);
        return packet;
    }

    public static int getInt(byte[] b, int off) {
        return ((b[off] & 0xFF) << 24) | ((b[off + 1] & 0xFF) << 16)
             | ((b[off + 2] & 0xFF) << 8) | (b[off + 3] & 0xFF);
    }

    private static void putInt(byte[] b, int off, int v) {
        b[off]     = (byte) ((v >>> 24) & 0xFF);
        b[off + 1] = (byte) ((v >>> 16) & 0xFF);
        b[off + 2] = (byte) ((v >>> 8)  & 0xFF);
        b[off + 3] = (byte) ( v         & 0xFF);
    }

    /** true if the frame CRC16 (bytes [62..63], low first) matches. */
    public static boolean checkFrameCrc(byte[] frame) {
        if (frame == null || frame.length != TOTAL_PACKET_SIZE) return false;
        int crc = crc16Modbus(frame, 0, CRC_OFFSET);
        return (frame[62] & 0xFF) == (crc & 0xFF) && (frame[63] & 0xFF) == ((crc >> 8) & 0xFF);
    }

    /** Decodes the error code of a NACK. */
    public static String errorName(int code) {
        switch (code) {
            case ERR_NONE:    return "NONE";
            case ERR_CRC:     return "CRC";
            case ERR_RANGE:   return "RANGE (address/size out of bounds)";
            case ERR_OPCODE:  return "OPCODE";
            case ERR_FLASH:   return "FLASH (flash write/verify error)";
            case ERR_SESSION: return "SESSION (no flashing session or timeout)";
            default:          return "UNKNOWN(" + code + ")";
        }
    }


    public static List<byte[]> preparePackets(byte[] data, byte opCode) {
        List<byte[]> packets = new ArrayList<>();
        if (data == null || data.length == 0) {
            return packets;
        }

        int totalPackets = (data.length + PAYLOAD_SIZE - 1) / PAYLOAD_SIZE;

        for (int i = 0; i < totalPackets; i++) {
            byte[] packet = new byte[TOTAL_PACKET_SIZE];

            packet[0] = opCode;

            int startAddr = i * PAYLOAD_SIZE;
            boolean isLast = (i == totalPackets - 1);
            int endAddr = isLast ? 0xFFFFFFFF : (startAddr + PAYLOAD_SIZE);

            packet[1] = (byte) ((startAddr >>> 24) & 0xFF);
            packet[2] = (byte) ((startAddr >>> 16) & 0xFF);
            packet[3] = (byte) ((startAddr >>> 8)  & 0xFF);
            packet[4] = (byte) ( startAddr         & 0xFF);

            packet[5] = (byte) ((endAddr >>> 24) & 0xFF);
            packet[6] = (byte) ((endAddr >>> 16) & 0xFF);
            packet[7] = (byte) ((endAddr >>> 8)  & 0xFF);
            packet[8] = (byte) ( endAddr         & 0xFF);

            for (int j = 0; j < PAYLOAD_SIZE; j++)
            {
                int dataIdx = startAddr + j;
                packet[HEADER_SIZE + j] = (dataIdx < data.length) ? data[dataIdx] : 0;
            }

            int crc = crc16Modbus(packet, 0, CRC_OFFSET);
            packet[62] = (byte)  (crc       & 0xFF);
            packet[63] = (byte) ((crc >> 8) & 0xFF);

            packets.add(packet);
        }

        return packets;
    }


    public static byte[] buildControlPacket(byte opCode, int address, byte[] extra) {
        byte[] packet = new byte[TOTAL_PACKET_SIZE];

        packet[0] = opCode;

        packet[1] = (byte) ((address >>> 24) & 0xFF);
        packet[2] = (byte) ((address >>> 16) & 0xFF);
        packet[3] = (byte) ((address >>> 8)  & 0xFF);
        packet[4] = (byte) ( address         & 0xFF);

    
        for (int i = 5; i < 9; i++) {
            packet[i] = 0;
        }

        // Payload
        if (extra != null) {
            System.arraycopy(
                    extra, 0,
                    packet, HEADER_SIZE,
                    Math.min(extra.length, PAYLOAD_SIZE)
            );
        }

        // CRC
        int crc = crc16Modbus(packet, 0, CRC_OFFSET);
        packet[62] = (byte)  (crc       & 0xFF);
        packet[63] = (byte) ((crc >> 8) & 0xFF);

        return packet;
    }


    public static int crc16Modbus(byte[] data, int offset, int length) {
        int crc = 0xFFFF;
        for (int i = offset; i < offset + length; i++) {
            crc ^= (data[i] & 0xFF);
            for (int j = 0; j < 8; j++) {
                if ((crc & 0x0001) != 0) {
                    crc >>>= 1;
                    crc ^= 0xA001;
                } else {
                    crc >>>= 1;
                }
            }
        }
        return crc & 0xFFFF;
    }


    public static String dump(byte[] packet) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < packet.length; i++) {
            sb.append(String.format("%02X ", packet[i] & 0xFF));
            if ((i + 1) % 16 == 0) sb.append('\n');
        }
        return sb.toString();
    }
}