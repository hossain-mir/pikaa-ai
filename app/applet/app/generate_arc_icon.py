import os
import math
import struct
import zlib

def write_png(filename, width, height, rgba_data):
    def make_chunk(chunk_type, data):
        type_bytes = chunk_type.encode('ascii')
        crc = zlib.crc32(type_bytes + data) & 0xffffffff
        return struct.pack('>I', len(data)) + type_bytes + data + struct.pack('>I', crc)

    header = b'\x89PNG\r\n\x1a\n'
    ihdr = make_chunk('IHDR', struct.pack('>IIBBBBB', width, height, 8, 6, 0, 0, 0))
    
    raw_rows = bytearray()
    for y in range(height):
        raw_rows.append(0) # Filter type 0
        start_idx = y * width * 4
        raw_rows.extend(rgba_data[start_idx : start_idx + width * 4])

    idat = make_chunk('IDAT', zlib.compress(bytes(raw_rows), 9))
    iend = make_chunk('IEND', b'')

    with open(filename, 'wb') as f:
        f.write(header + ihdr + idat + iend)

def lerp_color(c1, c2, t):
    t = max(0.0, min(1.0, t))
    return (
        int(c1[0] + (c2[0] - c1[0]) * t),
        int(c1[1] + (c2[1] - c1[1]) * t),
        int(c1[2] + (c2[2] - c1[2]) * t)
    )

def render_arc_logo(size, is_round=False):
    rgba = bytearray(size * size * 4)
    cx, cy = (size - 1) / 2.0, (size - 1) / 2.0
    max_radius = size / 2.0

    # Colors
    bg_dark = (18, 19, 26)       # #12131A Dark Charcoal
    bg_glow = (30, 32, 45)       # Soft elevated background tint
    
    # Left Gradient (Electric Blue / Azure)
    blue_light = (96, 165, 250)  # #60A5FA
    blue_main = (59, 130, 246)   # #3B82F6
    blue_deep = (29, 78, 216)    # #1D4ED8

    # Right Gradient (Warm Peach / Orange Glow)
    peach_light = (253, 186, 116)# #FDBA74
    orange_main = (249, 115, 22) # #F97316
    peach_deep = (251, 146, 60)  # #FB923C

    # Dome parameters
    dome_rx = size * 0.28  # Radius x
    dome_ry = size * 0.28  # Radius y
    stroke_thickness = size * 0.08

    for py in range(size):
        for px in range(size):
            dx = px - cx
            dy = py - cy
            dist = math.hypot(dx, dy)

            # Mask round corner if round icon
            if is_round and dist > max_radius:
                idx = (py * size + px) * 4
                rgba[idx:idx+4] = b'\x00\x00\x00\x00'
                continue

            # Base charcoal dark canvas
            r, g, b = bg_dark
            a = 255

            # Subtle radial background lighting
            if dist < max_radius:
                bg_factor = (1.0 - (dist / max_radius)) * 0.25
                r = min(255, int(r + bg_glow[0] * bg_factor))
                g = min(255, int(g + bg_glow[1] * bg_factor))
                b = min(255, int(b + bg_glow[2] * bg_factor))

            # Abstract Dome Arc geometry
            # Top half arc ellipse equation: (dx/dome_rx)^2 + (dy/dome_ry)^2 = 1 (for dy <= size*0.08)
            # Center of arc at (cx, cy + size*0.05)
            arc_dy = py - (cy + size * 0.04)
            
            # Normalized ellipse distance
            ellipse_val = math.hypot(dx / dome_rx, arc_dy / dome_ry)
            dist_from_arc = abs(ellipse_val - 1.0) * dome_rx

            # Only top & side dome arc (arc_dy <= dome_ry * 0.8)
            if arc_dy <= dome_ry * 0.85:
                # Gradient interpolation along X axis: -dome_rx to +dome_rx -> 0.0 (blue) to 1.0 (peach/orange)
                x_norm = (dx / (dome_rx * 1.1) + 1.0) / 2.0
                x_norm = max(0.0, min(1.0, x_norm))

                if x_norm < 0.5:
                    t = x_norm / 0.5
                    arc_color = lerp_color(blue_deep, blue_main, t)
                    arc_glow_col = lerp_color(blue_main, blue_light, t)
                else:
                    t = (x_norm - 0.5) / 0.5
                    arc_color = lerp_color(orange_main, peach_deep, t)
                    arc_glow_col = lerp_color(peach_deep, peach_light, t)

                # Outer soft neon glow around dome
                if dist_from_arc < stroke_thickness * 2.2:
                    glow_factor = math.exp(- (dist_from_arc * dist_from_arc) / (2.0 * stroke_thickness * stroke_thickness)) * 0.5
                    r = min(255, int(r + arc_glow_col[0] * glow_factor))
                    g = min(255, int(g + arc_glow_col[1] * glow_factor))
                    b = min(255, int(b + arc_glow_col[2] * glow_factor))

                # Core dome 3D arc body
                if dist_from_arc <= stroke_thickness * 0.65:
                    core_t = 1.0 - (dist_from_arc / (stroke_thickness * 0.65))
                    core_t = math.pow(core_t, 0.4) # Soft edge

                    # Top 3D highlight
                    highlight = max(0.0, 1.0 - abs(arc_dy + dome_ry*0.5) / dome_ry) * 0.35

                    final_r = min(255, int(arc_color[0] + 255 * highlight))
                    final_g = min(255, int(arc_color[1] + 255 * highlight))
                    final_b = min(255, int(arc_color[2] + 255 * highlight))

                    r = int(r * (1 - core_t) + final_r * core_t)
                    g = int(g * (1 - core_t) + final_g * core_t)
                    b = int(b * (1 - core_t) + final_b * core_t)

            idx = (py * size + px) * 4
            rgba[idx] = r
            rgba[idx+1] = g
            rgba[idx+2] = b
            rgba[idx+3] = a

    return bytes(rgba)

def main():
    base_dir = "/app/applet/app/src/main/res"
    densities = {
        "mipmap-mdpi": 48,
        "mipmap-hdpi": 72,
        "mipmap-xhdpi": 96,
        "mipmap-xxhdpi": 144,
        "mipmap-xxxhdpi": 192,
    }

    print("Generating Abstract Blue-Peach Dome App Icons across densities...")

    for folder, size in densities.items():
        dir_path = os.path.join(base_dir, folder)
        os.makedirs(dir_path, exist_ok=True)

        for webp in ["ic_launcher.webp", "ic_launcher_round.webp"]:
            p = os.path.join(dir_path, webp)
            if os.path.exists(p):
                os.remove(p)

        sq_rgba = render_arc_logo(size, is_round=False)
        write_png(os.path.join(dir_path, "ic_launcher.png"), size, size, sq_rgba)

        rd_rgba = render_arc_logo(size, is_round=True)
        write_png(os.path.join(dir_path, "ic_launcher_round.png"), size, size, rd_rgba)

        print(f"Generated {folder}: ic_launcher.png & ic_launcher_round.png ({size}x{size})")

    print("Done generating app icons successfully!")

if __name__ == "__main__":
    main()
