
def crc16(data):
    crc = 0xFFFF
    for b in data:
        crc ^= b
        for _ in range(8):
            crc = (crc >> 1) ^ 0xA001 if crc & 1 else crc >> 1
    return crc
def hx(s): return bytes.fromhex(s)
vecs = ["01 03 00 00 00 02","01 04 00 00 00 02","01 06 00 0A 00 01","01 06 00 0A 00 00","01 06 00 0C 00 1E","01 06 00 20 00 01","01 06 00 21 00 01","01 06 00 1F 00 00","01 04 00 10 00 01","01 10 00 00 00 02 04 00 01 00 02","01 10 00 00 00 02","01 04 04 00 F5 00 64","01 06 00 0C 00 1E","01 06 00 1F 00 00","01 03 04 00 F5 00 64","01 86 02","01 04 02 00 B6"]
for s in vecs:
    c = crc16(hx(s))
    print(s, "=> CRC16=0x%04X little: %02X %02X big: %02X %02X" % (c, c & 0xFF, c >> 8, c >> 8, c & 0xFF))
