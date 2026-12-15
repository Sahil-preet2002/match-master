use macroquad::prelude::*;

const DIGITS: [u8; 10] = [
    0b0111111, // 0: a b c d e f
    0b0000110, // 1: b c
    0b1011011, // 2: a b d e g
    0b1001111, // 3: a b c d g
    0b1100110, // 4: b c f g
    0b1101101, // 5: a c d f g
    0b1111101, // 6: a c d e f g
    0b0000111, // 7: a b c
    0b1111111, // 8
    0b1101111, // 9: a b c d f g
];

const SEGMENTS: [(f32, f32, f32, f32); 7] = [
    (0.18, 0.00, 0.82, 0.00), // a
    (0.88, 0.08, 0.88, 0.46), // b
    (0.88, 0.54, 0.88, 0.92), // c
    (0.18, 1.00, 0.82, 1.00), // d
    (0.12, 0.54, 0.12, 0.92), // e
    (0.12, 0.08, 0.12, 0.46), // f
    (0.18, 0.50, 0.82, 0.50), // g
];

#[derive(Clone, Copy)]
struct Stick {
    digit: usize,
    segment: usize,
}

fn digit_for(mask: u8) -> Option<usize> {
    DIGITS.iter().position(|&d| d == mask)
}

fn segment_rect(digit: usize, segment: usize, origin: Vec2, w: f32, h: f32) -> Rect {
    let (x1, y1, x2, y2) = SEGMENTS[segment];
    let p1 = vec2(origin.x + x1 * w, origin.y + y1 * h);
    let p2 = vec2(origin.x + x2 * w, origin.y + y2 * h);
    let thickness = w * 0.105;
    if (x2 - x1).abs() > (y2 - y1).abs() {
        Rect::new(p1.x, p1.y - thickness / 2.0, p2.x - p1.x, thickness)
    } else {
        Rect::new(p1.x - thickness / 2.0, p1.y, thickness, p2.y - p1.y)
    }
}

fn point_near_segment(p: Vec2, digit: usize, segment: usize, origin: Vec2, w: f32, h: f32) -> bool {
    let r = segment_rect(digit, segment, origin, w, h);
    let expanded = Rect::new(r.x - 12.0, r.y - 12.0, r.w + 24.0, r.h + 24.0);
    expanded.contains(p)
}

fn draw_match(digit: usize, segment: usize, origin: Vec2, w: f32, h: f32, selected: bool) {
    let (x1, y1, x2, y2) = SEGMENTS[segment];
    let p1 = vec2(origin.x + x1 * w, origin.y + y1 * h);
    let p2 = vec2(origin.x + x2 * w, origin.y + y2 * h);
    let wood = if selected { GOLD } else { Color::new(0.69, 0.43, 0.22, 1.0) };
    draw_line(p1.x, p1.y, p2.x, p2.y, w * 0.075, wood);
    draw_circle(p1.x, p1.y, w * 0.055, Color::new(0.78, 0.12, 0.18, 1.0));
    draw_circle(p2.x, p2.y, w * 0.055, Color::new(0.78, 0.12, 0.18, 1.0));
}

#[macroquad::main("Match Master")]
async fn main() {
    let mut masks = [DIGITS[3], DIGITS[6], DIGITS[9]];
    let mut selected: Option<Stick> = None;
    let mut moves = 0;
    let mut solved = false;
    let mut message = "Move ONE matchstick to make the biggest number!".to_string();

    loop {
        let sw = screen_width();
        let sh = screen_height();
        clear_background(Color::new(0.97, 0.97, 0.95, 1.0));

        draw_text("MATCH MASTER", 24.0, 48.0, 32.0, BLACK);
        draw_text("LEVEL 01", 24.0, 82.0, 20.0, DARKGRAY);

        let digit_w = (sw * 0.19).min(100.0);
        let digit_h = digit_w * 1.45;
        let gap = digit_w * 0.22;
        let total = digit_w * 3.0 + gap * 2.0;
        let start_x = (sw - total) / 2.0;
        let start_y = (sh - digit_h) * 0.40;

        for i in 0..3 {
            let origin = vec2(start_x + i as f32 * (digit_w + gap), start_y);
            for s in 0..7 {
                if masks[i] & (1 << s) != 0 {
                    draw_match(i, s, origin, digit_w, digit_h, selected.map_or(false, |v| v.digit == i && v.segment == s));
                }
            }
        }

        let (mx, my) = mouse_position();
        let pointer = vec2(mx, my);
        if is_mouse_button_pressed(MouseButton::Left) && !solved {
            selected = None;
            'outer: for i in 0..3 {
                let origin = vec2(start_x + i as f32 * (digit_w + gap), start_y);
                for s in 0..7 {
                    if masks[i] & (1 << s) != 0 && point_near_segment(pointer, i, s, origin, digit_w, digit_h) {
                        selected = Some(Stick { digit: i, segment: s });
                        break 'outer;
                    }
                }
            }
        }

        if is_mouse_button_released(MouseButton::Left) {
            if let Some(from) = selected {
                'target: for i in 0..3 {
                    let origin = vec2(start_x + i as f32 * (digit_w + gap), start_y);
                    for s in 0..7 {
                        if masks[i] & (1 << s) == 0 && point_near_segment(pointer, i, s, origin, digit_w, digit_h) {
                            masks[from.digit] &= !(1 << from.segment);
                            masks[i] |= 1 << s;
                            moves += 1;
                            let number = (digit_for(masks[0]), digit_for(masks[1]), digit_for(masks[2]));
                            solved = moves == 1 && number == (Some(9), Some(6), Some(5));
                            message = if solved {
                                "Excellent! You made 965.".to_string()
                            } else if moves >= 1 {
                                "Not quite. Press Reset and try again.".to_string()
                            } else {
                                "Keep going!".to_string()
                            };
                            break 'target;
                        }
                    }
                }
            }
            selected = None;
        }

        let panel_y = start_y + digit_h + 55.0;
        draw_text(&message, 22.0, panel_y, 20.0, if solved { DARKGREEN } else { DARKGRAY });
        draw_text(&format!("MOVES: {}/1", moves), 24.0, panel_y + 42.0, 22.0, BLACK);

        let button = Rect::new(sw / 2.0 - 85.0, sh - 95.0, 170.0, 54.0);
        draw_rectangle(button.x, button.y, button.w, button.h, Color::new(0.12, 0.12, 0.14, 1.0));
        draw_text("RESET", button.x + 54.0, button.y + 35.0, 24.0, WHITE);
        if is_mouse_button_pressed(MouseButton::Left) && button.contains(pointer) {
            masks = [DIGITS[3], DIGITS[6], DIGITS[9]];
            selected = None;
            moves = 0;
            solved = false;
            message = "Move ONE matchstick to make the biggest number!".to_string();
        }

        draw_text("Drag a matchstick onto an empty segment", 18.0, sh - 24.0, 16.0, GRAY);
        next_frame().await;
    }
}
