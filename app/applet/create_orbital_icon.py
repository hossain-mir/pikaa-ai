#!/usr/bin/env python3
import struct
import zlib
import math
import os

WIDTH = 512
HEIGHT = 512

def create_orbital_icon():
    pixels = bytearray(WIDTH * HEIGHT * 4)

    def set_pixel(x, y, r, g, b, a):
        if 0 <= x < WIDTH and 0 <= y < HEIGHT:
            idx = (y * WIDTH + x) * 4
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

    # 1. Background: Deep Space Midnight #060913 with subtle electric blue-violet nebula radial glow
    bg_r, bg_g, bg_b = 0x06, 0x09, 0x13
    cx, cy = 256.0, 256.0
    for y in range(HEIGHT):
        for x in range(WIDTH):
            idx = (y * WIDTH + x) * 4
            dx = x - cx
            dy = y - cy
            dist = math.sqrt(dx*dx + dy*dy)
            factor = max(0.0, 1.0 - dist / 320.0)
            r = int(bg_r + 18 * factor)
            g = int(bg_g + 14 * factor)
            b = int(bg_b + 48 * factor)
            pixels[idx] = r
            pixels[idx+1] = g
            pixels[idx+2] = b
            pixels[idx+3] = 255

    sphere_radius = 110.0

    # Tilted orbital ribbon:
    tilt_rad = math.radians(-16.0)
    cos_t = math.cos(tilt_rad)
    sin_t = math.sin(tilt_rad)

    def ribbon_center(theta):
        a = 162.0
        b = 56.0
        lx = a * math.cos(theta)
        ly = b * math.sin(theta)
        lz = math.sin(theta)
        rx = cx + lx * cos_t - ly * sin_t
        ry = cy + lx * sin_t + ly * cos_t
        return rx, ry, lz

    num_pts = 720
    ribbon_pts = []
    for i in range(num_pts):
        th = 2.0 * math.pi * (i / float(num_pts))
        rx, ry, rz = ribbon_center(th)
        ribbon_pts.append((rx, ry, rz, th))

    def ribbon_thickness(theta):
        return 22.0 + 8.0 * math.cos(theta - math.pi * 0.9)

    # 2. Draw BACK HALF of ribbon (where z < -0.05, behind the sphere)
    for y in range(HEIGHT):
        for x in range(WIDTH):
            min_d = 999.0
            best_th = 0.0
            for rx, ry, rz, th in ribbon_pts:
                if rz < 0.0:
                    d = math.sqrt((x - rx)**2 + (y - ry)**2)
                    thk = ribbon_thickness(th)
                    d_edge = d - thk
                    if d_edge < min_d:
                        min_d = d_edge
                        best_th = th

            if 0.0 < min_d <= 22.0:
                glow_f = (1.0 - min_d / 22.0) ** 1.8
                set_pixel(x, y, 79, 70, 229, int(glow_f * 90))

            if min_d <= 1.5:
                t = (math.sin(best_th) + 1.0) * 0.5
                cr = int(37 * (1 - t) + 147 * t)
                cg = int(99 * (1 - t) + 51 * t)
                cb = int(235 * (1 - t) + 234 * t)
                if min_d < -1.0:
                    alpha = 255
                else:
                    alpha = int(255 * (1.0 - (min_d + 1.0) / 2.5))
                set_pixel(x, y, cr, cg, cb, alpha)

    # 3. Draw SPHERE with 3D lighting
    lx_dir, ly_dir, lz_dir = -0.55, -0.65, 0.52
    l_len = math.sqrt(lx_dir**2 + ly_dir**2 + lz_dir**2)
    lx_dir /= l_len
    ly_dir /= l_len
    lz_dir /= l_len

    for y in range(HEIGHT):
        for x in range(WIDTH):
            dx = x - cx
            dy = y - cy
            dist_sq = dx*dx + dy*dy
            dist = math.sqrt(dist_sq)

            if 0 < dist - sphere_radius <= 16.0:
                glow_factor = (1.0 - (dist - sphere_radius) / 16.0) ** 1.6
                set_pixel(x, y, 59, 130, 246, int(glow_factor * 60))

            if dist <= sphere_radius + 1.2:
                nx = dx / sphere_radius
                ny = dy / sphere_radius
                nz_sq = max(0.0, 1.0 - (nx*nx + ny*ny))
                nz = math.sqrt(nz_sq)

                diffuse = max(0.0, nx * lx_dir + ny * ly_dir + nz * lz_dir)
                base_lum = 0.05 + 0.35 * diffuse

                hx, hy, hz = lx_dir, ly_dir, lz_dir + 1.0
                h_len = math.sqrt(hx*hx + hy*hy + hz*hz)
                hx /= h_len
                hy /= h_len
                hz /= h_len
                spec = max(0.0, nx * hx + ny * hy + nz * hz) ** 18

                rim = max(0.0, -nx * 0.6 - ny * 0.4 + nz * 0.2) ** 3

                sr = int(min(255, (10 + 35 * base_lum + 120 * spec + 30 * rim)))
                sg = int(min(255, (14 + 45 * base_lum + 140 * spec + 60 * rim)))
                sb = int(min(255, (26 + 75 * base_lum + 220 * spec + 140 * rim)))

                if dist < sphere_radius - 1.0:
                    alpha = 255
                else:
                    alpha = int(255 * max(0.0, min(1.0, (sphere_radius + 1.2 - dist) / 2.2)))
                set_pixel(x, y, sr, sg, sb, alpha)

    # 4. Draw FRONT HALF of orbital ribbon (where z >= -0.05, in front of the sphere)
    for y in range(HEIGHT):
        for x in range(WIDTH):
            min_d = 999.0
            best_th = 0.0
            for rx, ry, rz, th in ribbon_pts:
                if rz >= -0.15:
                    d = math.sqrt((x - rx)**2 + (y - ry)**2)
                    thk = ribbon_thickness(th)
                    d_edge = d - thk
                    if d_edge < min_d:
                        min_d = d_edge
                        best_th = th

            if 0.0 < min_d <= 28.0:
                glow_f = (1.0 - min_d / 28.0) ** 1.6
                set_pixel(x, y, 96, 165, 250, int(glow_f * 130))

            if min_d <= 1.5:
                t = (math.cos(best_th) + 1.0) * 0.5
                if t < 0.5:
                    f = t / 0.5
                    cr = int(192 * (1 - f) + 59 * f)
                    cg = int(132 * (1 - f) + 130 * f)
                    cb = int(252 * (1 - f) + 246 * f)
                else:
                    f = (t - 0.5) / 0.5
                    cr = int(59 * (1 - f) + 124 * f)
                    cg = int(130 * (1 - f) + 58 * f)
                    cb = int(246 * (1 - f) + 237 * f)

                if min_d < -0.8:
                    alpha = 255
                else:
                    alpha = int(255 * max(0.0, min(1.0, (1.5 - min_d) / 2.3)))

                set_pixel(x, y, cr, cg, cb, alpha)

    # 5. Fine specular highlight along the upper ridge of front ribbon
    for rx, ry, rz, th in ribbon_pts:
        if rz >= 0.0:
            ridge_x = int(rx - 8.0 * sin_t)
            ridge_y = int(ry - 8.0 * cos_t)
            for ox in (-1, 0, 1):
                for oy in (-1, 0, 1):
                    set_pixel(ridge_x + ox, ridge_y + oy, 230, 245, 255, 140)

    # Encode as standard PNG
    raw_data = bytearray()
    for y in range(HEIGHT):
        raw_data.append(0)
        raw_data.extend(pixels[y * WIDTH * 4 : (y + 1) * WIDTH * 4])

    compressed = zlib.compress(raw_data, 9)

    png = bytearray(b"\x89PNG\r\n\x1a\n")
    ihdr_data = struct.pack(">IIBBBBB", WIDTH, HEIGHT, 8, 6, 0, 0, 0)
    ihdr_crc = zlib.crc32(b"IHDR" + ihdr_data) & 0xffffffff
    png.extend(struct.pack(">I", len(ihdr_data)))
    png.extend(b"IHDR")
    png.extend(ihdr_data)
    png.extend(struct.pack(">I", ihdr_crc))

    idat_crc = zlib.crc32(b"IDAT" + compressed) & 0xffffffff
    png.extend(struct.pack(">I", len(compressed)))
    png.extend(b"IDAT")
    png.extend(compressed)
    png.extend(struct.pack(">I", idat_crc))

    iend_crc = zlib.crc32(b"IEND") & 0xffffffff
    png.extend(struct.pack(">I", 0))
    png.extend(b"IEND")
    png.extend(struct.pack(">I", iend_crc))

    output_path = "hs_orbital_logo.png"
    with open(output_path, "wb") as f:
        f.write(png)
    print(f"Generated {output_path} successfully!")

if __name__ == "__main__":
    create_orbital_icon()
