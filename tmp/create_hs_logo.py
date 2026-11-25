#!/usr/bin/env python3
import struct
import zlib
import math

WIDTH = 512
HEIGHT = 512

def create_png():
    # RGBA buffer
    pixels = bytearray(WIDTH * HEIGHT * 4)

    def set_pixel(x, y, r, g, b, a):
        if 0 <= x < WIDTH and 0 <= y < HEIGHT:
            idx = (y * WIDTH + x) * 4
            # Alpha blend over existing
            src_a = a / 255.0
            dst_a = pixels[idx + 3] / 255.0
            out_a = src_a + dst_a * (1.0 - src_a)
            if out_a > 0:
                out_r = (r * src_a + pixels[idx] * dst_a * (1.0 - src_a)) / out_a
                out_g = (g * src_a + pixels[idx+1] * dst_a * (1.0 - src_a)) / out_a
                out_b = (b * src_a + pixels[idx+2] * dst_a * (1.0 - src_a)) / out_a
                pixels[idx] = int(min(255, max(0, out_r)))
                pixels[idx+1] = int(min(255, max(0, out_g)))
                pixels[idx+2] = int(min(255, max(0, out_b)))
                pixels[idx+3] = int(min(255, max(0, out_a * 255.0)))

    # 1. Fill base dark background #07050E
    bg_r, bg_g, bg_b = 0x07, 0x05, 0x0E
    for y in range(HEIGHT):
        for x in range(WIDTH):
            idx = (y * WIDTH + x) * 4
            # Subtle radial background gradient
            dx = x - 256
            dy = y - 256
            dist = math.sqrt(dx*dx + dy*dy)
            # Center radial glow
            factor = max(0.0, 1.0 - dist / 280.0)
            r = int(bg_r + 28 * factor)
            g = int(bg_g + 12 * factor)
            b = int(bg_b + 44 * factor)
            pixels[idx] = r
            pixels[idx+1] = g
            pixels[idx+2] = b
            pixels[idx+3] = 255

    # Signed Distance Functions for clean geometric rendering
    def sd_box(px, py, bx, by):
        dx = abs(px) - bx
        dy = abs(py) - by
        return math.sqrt(max(dx, 0.0)**2 + max(dy, 0.0)**2) + min(max(dx, dy), 0.0)

    def sd_rounded_box(px, py, bx, by, r):
        return sd_box(px, py, bx - r, by - r) - r

    # Distance function for "H"
    def dist_h(px, py):
        # H is centered at x=183, y=256. Half width = 61, half height = 100.
        # Bar thickness = 36 -> half thickness = 18.
        # Left bar: center at x = 140, y = 256. half_w = 18, half_h = 100.
        d_left = sd_rounded_box(px - 140, py - 256, 18, 100, 7)
        # Right bar: center at x = 226, y = 256. half_w = 18, half_h = 100.
        d_right = sd_rounded_box(px - 226, py - 256, 18, 100, 7)
        # Crossbar: center at x = 183, y = 256. half_w = 32, half_h = 18.
        d_cross = sd_rounded_box(px - 183, py - 256, 32, 18, 4)
        return min(d_left, d_right, d_cross)

    # Distance function for "S"
    def dist_s(px, py):
        # S is centered at x=329, y=256. Half width = 61, half height = 100.
        # Thickness = 36.
        # Top bar: center at x = 341, y = 174. half_w = 48, half_h = 18.
        d_top = sd_rounded_box(px - 341, py - 174, 48, 18, 9)
        # Top-left vertical: center at x = 286, y = 206. half_w = 18, half_h = 42.
        d_tl = sd_rounded_box(px - 286, py - 206, 18, 42, 9)
        # Middle crossbar: center at x = 329, y = 256. half_w = 61, half_h = 18.
        d_mid = sd_rounded_box(px - 329, py - 256, 61, 18, 7)
        # Bottom-right vertical: center at x = 372, y = 306. half_w = 18, half_h = 42.
        d_br = sd_rounded_box(px - 372, py - 306, 18, 42, 9)
        # Bottom bar: center at x = 317, y = 338. half_w = 48, half_h = 18.
        d_bot = sd_rounded_box(px - 317, py - 338, 48, 18, 9)
        return min(d_top, d_tl, d_mid, d_br, d_bot)

    def dist_hs(px, py):
        return min(dist_h(px, py), dist_s(px, py))

    # Outer decorative squircle border (rounded app icon badge)
    # from x=52 to 460, y=52 to 460. Center=256, half_w=204, half_h=204, radius=76.
    def dist_badge(px, py):
        return sd_rounded_box(px - 256, py - 256, 204, 204, 76)

    # Render badge border & glow
    for y in range(HEIGHT):
        for x in range(WIDTH):
            d_b = dist_badge(x, y)
            # Neon border at d_b around 0
            if -3.5 <= d_b <= 3.5:
                # Gradient around border from violet top to deep purple bottom
                t = y / float(HEIGHT)
                br = int(0xE8 * (1 - t) + 0x7C * t)
                bg = int(0x79 * (1 - t) + 0x3A * t)
                bb = int(0xF9 * (1 - t) + 0xED * t)
                alpha = int(255 * (1.0 - abs(d_b) / 3.5))
                set_pixel(x, y, br, bg, bb, alpha)
            elif 3.5 < d_b <= 18:
                # Soft outer glow
                glow_factor = (1.0 - (d_b - 3.5) / 14.5) ** 1.8
                set_pixel(x, y, 168, 85, 247, int(glow_factor * 110))

    # Render "HS" Letter Glow
    for y in range(120, 392):
        for x in range(90, 422):
            d = dist_hs(x, y)
            if 0 < d <= 28:
                # Outer purple glow
                glow_f = (1.0 - d / 28.0) ** 1.5
                set_pixel(x, y, 192, 132, 252, int(glow_f * 150))
            elif d <= 0:
                pass

    # Render "HS" Solid Monogram with High-Quality Antialiasing & Gradient
    # Antialiasing: 3x3 supersampling along boundaries
    for y in range(145, 368):
        # Vertical gradient factor from top (y=156) to bottom (y=356)
        t = max(0.0, min(1.0, (y - 156) / 200.0))
        # Gradient colors:
        # Top: Electric Violet #E879F9 (232, 121, 249)
        # Mid: Neon Purple #C084FC (192, 132, 252)
        # Bottom: Deep Vibrant Purple #8B5CF6 (139, 92, 246)
        if t < 0.5:
            f = t / 0.5
            cr = int(232 * (1 - f) + 192 * f)
            cg = int(121 * (1 - f) + 132 * f)
            cb = int(249 * (1 - f) + 252 * f)
        else:
            f = (t - 0.5) / 0.5
            cr = int(192 * (1 - f) + 139 * f)
            cg = int(132 * (1 - f) + 92 * f)
            cb = int(252 * (1 - f) + 246 * f)

        for x in range(110, 402):
            d = dist_hs(x, y)
            if d < -1.5:
                # Fully inside
                set_pixel(x, y, cr, cg, cb, 255)
            elif d < 1.5:
                # Boundary antialiasing
                coverage = 0
                for sy in (-0.33, 0.0, 0.33):
                    for sx in (-0.33, 0.0, 0.33):
                        if dist_hs(x + sx, y + sy) <= 0:
                            coverage += 1
                alpha = int(255 * (coverage / 9.0))
                if alpha > 0:
                    set_pixel(x, y, cr, cg, cb, alpha)

    # Encode as standard PNG
    raw_data = bytearray()
    for y in range(HEIGHT):
        raw_data.append(0) # filter type 0 (None)
        raw_data.extend(pixels[y * WIDTH * 4 : (y + 1) * WIDTH * 4])

    compressed = zlib.compress(raw_data, 9)

    png = bytearray(b"\x89PNG\r\n\x1a\n")
    # IHDR
    ihdr_data = struct.pack(">IIBBBBB", WIDTH, HEIGHT, 8, 6, 0, 0, 0)
    ihdr_crc = zlib.crc32(b"IHDR" + ihdr_data) & 0xffffffff
    png.extend(struct.pack(">I", len(ihdr_data)))
    png.extend(b"IHDR")
    png.extend(ihdr_data)
    png.extend(struct.pack(">I", ihdr_crc))

    # IDAT
    idat_crc = zlib.crc32(b"IDAT" + compressed) & 0xffffffff
    png.extend(struct.pack(">I", len(compressed)))
    png.extend(b"IDAT")
    png.extend(compressed)
    png.extend(struct.pack(">I", idat_crc))

    # IEND
    iend_crc = zlib.crc32(b"IEND") & 0xffffffff
    png.extend(struct.pack(">I", 0))
    png.extend(b"IEND")
    png.extend(struct.pack(">I", iend_crc))

    with open("/tmp/hs_logo_master.png", "wb") as f:
        f.write(png)
    print("Generated /tmp/hs_logo_master.png successfully!")

if __name__ == "__main__":
    create_png()
