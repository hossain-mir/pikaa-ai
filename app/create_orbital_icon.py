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
            # Subtle ambient nebula
            factor = max(0.0, 1.0 - dist / 320.0)
            r = int(bg_r + 18 * factor)
            g = int(bg_g + 14 * factor)
            b = int(bg_b + 48 * factor)
            pixels[idx] = r
            pixels[idx+1] = g
            pixels[idx+2] = b
            pixels[idx+3] = 255

    sphere_radius = 110.0

    # Parametric curve for the 3D orbital ribbon:
    # A tilted ellipse / helix around the sphere (radius ~ 160 x 65, tilt angle ~ -18 deg)
    # Angle theta from 0 to 2*pi
    tilt_rad = math.radians(-16.0)
    cos_t = math.cos(tilt_rad)
    sin_t = math.sin(tilt_rad)

    def ribbon_center(theta):
        # Semi-major axis a=165, semi-minor b=58
        a = 162.0
        b = 56.0
        # Untilted coordinates
        lx = a * math.cos(theta)
        ly = b * math.sin(theta)
        lz = math.sin(theta) # z > 0 is in front of sphere, z < 0 is behind sphere
        # Rotated by tilt
        rx = cx + lx * cos_t - ly * sin_t
        ry = cy + lx * sin_t + ly * cos_t
        return rx, ry, lz

    # Precalculate ribbon path points
    num_pts = 720
    ribbon_pts = []
    for i in range(num_pts):
        th = 2.0 * math.pi * (i / float(num_pts))
        rx, ry, rz = ribbon_center(th)
        ribbon_pts.append((rx, ry, rz, th))

    # Ribbon width varies: thicker on the left wing and front, sleek taper
    def ribbon_thickness(theta):
        # Thicker on left (theta ~ pi) and right (theta ~ 0)
        return 22.0 + 8.0 * math.cos(theta - math.pi * 0.9)

    # 2. Draw BACK HALF of ribbon (where z < -0.05, behind the sphere)
    for y in range(HEIGHT):
        for x in range(WIDTH):
            # Distance to back ribbon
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

            # Soft glow for back ribbon
            if 0.0 < min_d <= 22.0:
                glow_f = (1.0 - min_d / 22.0) ** 1.8
                set_pixel(x, y, 79, 70, 229, int(glow_f * 90)) # Deep indigo-violet glow

            # Solid back ribbon
            if min_d <= 1.5:
                # Color gradient along angle:
                # Blue (37, 99, 235) to Violet (147, 51, 234)
                t = (math.sin(best_th) + 1.0) * 0.5
                cr = int(37 * (1 - t) + 147 * t)
                cg = int(99 * (1 - t) + 51 * t)
                cb = int(235 * (1 - t) + 234 * t)
                # Antialiasing
                if min_d < -1.0:
                    alpha = 255
                else:
                    alpha = int(255 * (1.0 - (min_d + 1.0) / 2.5))
                set_pixel(x, y, cr, cg, cb, alpha)

    # 3. Draw SPHERE with 3D lighting
    # Light source from top-left (lx=-0.55, ly=-0.65, lz=0.52)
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

            # Outer sphere glow / rim glow
            if 0 < dist - sphere_radius <= 16.0:
                glow_factor = (1.0 - (dist - sphere_radius) / 16.0) ** 1.6
                set_pixel(x, y, 59, 130, 246, int(glow_factor * 60))

            if dist <= sphere_radius + 1.2:
                # Point on unit sphere normal
                nx = dx / sphere_radius
                ny = dy / sphere_radius
                nz_sq = max(0.0, 1.0 - (nx*nx + ny*ny))
                nz = math.sqrt(nz_sq)

                # Diffuse dot product
                diffuse = max(0.0, nx * lx_dir + ny * ly_dir + nz * lz_dir)
                # Ambient base (deep velvety dark obsidian / black)
                # Core tone: #090D18 to #1E293B
                base_lum = 0.05 + 0.35 * diffuse

                # Specular highlight (soft 3D sheen)
                # Half vector
                hx, hy, hz = lx_dir, ly_dir, lz_dir + 1.0
                h_len = math.sqrt(hx*hx + hy*hy + hz*hz)
                hx /= h_len
                hy /= h_len
                hz /= h_len
                spec = max(0.0, nx * hx + ny * hy + nz * hz) ** 18

                # Rim light on bottom right from blue reflection
                rim = max(0.0, -nx * 0.6 - ny * 0.4 + nz * 0.2) ** 3

                sr = int(min(255, (10 + 35 * base_lum + 120 * spec + 30 * rim)))
                sg = int(min(255, (14 + 45 * base_lum + 140 * spec + 60 * rim)))
                sb = int(min(255, (26 + 75 * base_lum + 220 * spec + 140 * rim)))

                # Antialiasing at sphere border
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

            # Soft glow for front ribbon
            if 0.0 < min_d <= 28.0:
                glow_f = (1.0 - min_d / 28.0) ** 1.6
                set_pixel(x, y, 96, 165, 250, int(glow_f * 130))

            # Solid front ribbon with electric blue -> violet gradient
            if min_d <= 1.5:
                # Gradient parameter based on theta
                # Left tip: Neon Violet #C084FC (192, 132, 252)
                # Front center: Electric Blue #3B82F6 (59, 130, 246)
                # Right tip: Deep Indigo-Violet #7C3AED (124, 58, 237)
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

                # Add a sharp specular luminous edge along top of ribbon
                # Vector normal to ribbon path
                if min_d < -0.8:
                    alpha = 255
                else:
                    alpha = int(255 * max(0.0, min(1.0, (1.5 - min_d) / 2.3)))

                set_pixel(x, y, cr, cg, cb, alpha)

    # 5. Fine specular highlight along the upper ridge of front ribbon
    for rx, ry, rz, th in ribbon_pts:
        if rz >= 0.0:
            thk = ribbon_thickness(th)
            # Upper ridge point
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

    output_path = "/app/hs_orbital_logo.png"
    with open(output_path, "wb") as f:
        f.write(png)
    print(f"Generated {output_path} successfully!")

if __name__ == "__main__":
    create_orbital_icon()
