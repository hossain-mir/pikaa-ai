import os
import math
import struct
import zlib

def write_png(filename, width, height, rgba_data):
    # Construct raw PNG chunks
    def make_chunk(chunk_type, data):
        type_bytes = chunk_type.encode('ascii')
        crc = zlib.crc32(type_bytes + data) & 0xffffffff
        return struct.pack('>I', len(data)) + type_bytes + data + struct.pack('>I', crc)

    header = b'\x89PNG\r\n\x1a\n'
    ihdr = make_chunk('IHDR', struct.pack('>IIBBBBB', width, height, 8, 6, 0, 0, 0))
    
    raw_rows = bytearray()
    for y in range(height):
        raw_rows.append(0) # Filter type 0 (None)
        start_idx = y * width * 4
        raw_rows.extend(rgba_data[start_idx : start_idx + width * 4])

    idat = make_chunk('IDAT', zlib.compress(bytes(raw_rows), 9))
    iend = make_chunk('IEND', b'')

    with open(filename, 'wb') as f:
        f.write(header + ihdr + idat + iend)

def render_hs_icon(size, is_round=False):
    rgba = bytearray(size * size * 4)
    cx, cy = (size - 1) / 2.0, (size - 1) / 2.0
    max_radius = size / 2.0

    # Colors
    bg_color = (10, 5, 24)        # #0A0518
    glow_color = (168, 85, 247)   # #A855F7 Neon Purple
    ring_color = (233, 213, 255)  # #E9D5FF Pale Purple/White
    hs_color = (255, 255, 255)    # #FFFFFF Pure White

    # Geometry relative to size
    ring_radius = size * 0.35
    ring_thickness = size * 0.04
    glow_thickness = size * 0.12

    # Monogram dimensions
    # 'H' occupies x: [cx - 0.22*size, cx - 0.03*size], y: [cy - 0.20*size, cy + 0.20*size]
    # 'S' occupies x: [cx + 0.03*size, cx + 0.22*size], y: [cy - 0.20*size, cy + 0.20*size]
    
    h_x_min, h_x_max = cx - 0.23 * size, cx - 0.03 * size
    s_x_min, s_x_max = cx + 0.03 * size, cx + 0.23 * size
    y_min, y_max = cy - 0.20 * size, cy + 0.20 * size
    stroke_w = max(1.5, size * 0.045)

    for py in range(size):
        for px in range(size):
            dx = px - cx
            dy = py - cy
            dist = math.hypot(dx, dy)

            # Round mask check for round icon
            if is_round and dist > max_radius:
                idx = (py * size + px) * 4
                rgba[idx:idx+4] = b'\x00\x00\x00\x00'
                continue

            # Base background
            r, g, b = bg_color
            a = 255

            # Ambient center glow
            center_dist_norm = dist / max_radius
            if center_dist_norm < 1.0:
                glow_factor = math.pow(1.0 - center_dist_norm, 1.8) * 0.45
                r = min(255, int(r + glow_color[0] * glow_factor))
                g = min(255, int(g + glow_color[1] * glow_factor))
                b = min(255, int(b + glow_color[2] * glow_factor))

            # Glowing ring calculation
            dist_from_ring = abs(dist - ring_radius)
            if dist_from_ring < glow_thickness:
                # Soft neon glow around ring
                ring_glow = math.exp(- (dist_from_ring * dist_from_ring) / (2.0 * ring_thickness * ring_thickness))
                r = min(255, int(r + glow_color[0] * ring_glow * 0.6))
                g = min(255, int(g + glow_color[1] * ring_glow * 0.6))
                b = min(255, int(b + glow_color[2] * ring_glow * 0.6))

            if dist_from_ring <= ring_thickness:
                # Core bright ring
                t = 1.0 - (dist_from_ring / ring_thickness)
                core_intensity = math.pow(t, 0.5)
                r = int(r * (1 - core_intensity) + ring_color[0] * core_intensity)
                g = int(g * (1 - core_intensity) + ring_color[1] * core_intensity)
                b = int(b * (1 - core_intensity) + ring_color[2] * core_intensity)

            # Letter 'H' calculation
            # Vertical left bar, vertical right bar, horizontal crossbar
            d_h_left = abs(px - h_x_min) if y_min <= py <= y_max else math.hypot(px - h_x_min, min(abs(py - y_min), abs(py - y_max)))
            d_h_right = abs(px - (h_x_min + (h_x_max - h_x_min)*0.65)) if y_min <= py <= y_max else math.hypot(px - (h_x_min + (h_x_max - h_x_min)*0.65), min(abs(py - y_min), abs(py - y_max)))
            d_h_mid = abs(py - cy) if h_x_min <= px <= (h_x_min + (h_x_max - h_x_min)*0.65) else 999.0
            
            d_h = min(d_h_left, d_h_right, d_h_mid)

            # Letter 'S' calculation
            # Top bar, top-left spine, mid bar, bottom-right spine, bottom bar
            s_w = s_x_max - s_x_min
            s_mid_x = s_x_min + s_w * 0.5
            s_mid_y = cy

            # S segments distance
            d_s_top = abs(py - y_min) if s_x_min <= px <= s_x_max else 999.0
            d_s_top_spine = abs(px - s_x_min) if y_min <= py <= s_mid_y else 999.0
            d_s_mid = abs(py - s_mid_y) if s_x_min <= px <= s_x_max else 999.0
            d_s_bot_spine = abs(px - s_x_max) if s_mid_y <= py <= y_max else 999.0
            d_s_bot = abs(py - y_max) if s_x_min <= px <= s_x_max else 999.0

            d_s = min(d_s_top, d_s_top_spine, d_s_mid, d_s_bot_spine, d_s_bot)

            d_letter = min(d_h, d_s)

            # Render Letter with Neon Purple Glow + White Core
            if d_letter < stroke_w * 2.5:
                # Outer letter glow
                letter_glow = math.exp(- (d_letter * d_letter) / (2.0 * stroke_w * stroke_w)) * 0.7
                r = min(255, int(r + glow_color[0] * letter_glow))
                g = min(255, int(g + glow_color[1] * letter_glow))
                b = min(255, int(b + glow_color[2] * letter_glow))

            if d_letter <= stroke_w * 0.8:
                # Solid white letter stroke
                factor = 1.0 - (d_letter / (stroke_w * 0.8))
                factor = math.pow(factor, 0.4)
                r = int(r * (1 - factor) + hs_color[0] * factor)
                g = int(g * (1 - factor) + hs_color[1] * factor)
                b = int(b * (1 - factor) + hs_color[2] * factor)

            idx = (py * size + px) * 4
            rgba[idx] = r
            rgba[idx+1] = g
            rgba[idx+2] = b
            rgba[idx+3] = a

    return bytes(rgba)

def main():
    base_dir = "/app/src/main/res"
    densities = {
        "mipmap-mdpi": 48,
        "mipmap-hdpi": 72,
        "mipmap-xhdpi": 96,
        "mipmap-xxhdpi": 144,
        "mipmap-xxxhdpi": 192,
    }

    print("Generating HS Launcher Icons across all density folders...")

    for folder, size in densities.items():
        dir_path = os.path.join(base_dir, folder)
        os.makedirs(dir_path, exist_ok=True)

        # Remove old webp files if present to prevent resource conflicts
        for webp in ["ic_launcher.webp", "ic_launcher_round.webp"]:
            p = os.path.join(dir_path, webp)
            if os.path.exists(p):
                os.remove(p)

        # Square Launcher Icon
        sq_rgba = render_hs_icon(size, is_round=False)
        write_png(os.path.join(dir_path, "ic_launcher.png"), size, size, sq_rgba)

        # Round Launcher Icon
        rd_rgba = render_hs_icon(size, is_round=True)
        write_png(os.path.join(dir_path, "ic_launcher_round.png"), size, size, rd_rgba)

        print(f"Generated {folder}: ic_launcher.png & ic_launcher_round.png ({size}x{size})")

    print("Done generating launcher icons successfully!")

if __name__ == "__main__":
    main()
