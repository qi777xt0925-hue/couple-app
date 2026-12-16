# 시험용 낙서(투명 바탕에 주황 고리) PNG를 base64로 찍는다
import zlib, struct, base64, sys
N = 240
rows = b''
for y in range(N):
    row = b'\x00'
    for x in range(N):
        d = ((x - N / 2) ** 2 + (y - N / 2) ** 2) ** 0.5
        row += bytes([232, 119, 90, 255]) if 70 < d < 90 else bytes([0, 0, 0, 0])
    rows += row
def chunk(t, d): return struct.pack('>I', len(d)) + t + d + struct.pack('>I', zlib.crc32(t + d) & 0xffffffff)
png = b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', N, N, 8, 6, 0, 0, 0)) + chunk(b'IDAT', zlib.compress(rows, 9)) + chunk(b'IEND', b'')
sys.stdout.write(base64.b64encode(png).decode())
