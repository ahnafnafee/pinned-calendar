"""Warp screenshot popout cards so they lie in the 3D phone's screen plane.

The phone in each board is a 3d-studio device (yaw +/-16, pitch 4, lens 24). A popout card
looks right only when it follows the phone's real screen projection at the spot where it is
shown, then is enlarged; rotating it in CSS or warping it with the projection of where it was
cut from leaves its rows out of line with the phone's.

1. Put _popout_calib.png (1280x2856, red markers every 250 px from 140,180) in the phone as its
   screenshot on one board per yaw, hide the card, export the board at scale 0.5.
2. python design/_warp_popouts.py --cal-pos <yaw+16 export> --cal-neg <yaw-16 export> --cards <dir>
   <dir> holds the flat card crops (d_*.png). Warped cards are written there as w_*.png and
   the script prints each card's x, y, width and height on the 1080x1920 board.
3. Restore the phone screenshots and place each w_*.png at the printed box with rotation 0.
Rerun step 1 whenever the phone's position, size, angle or lens changes.
"""
import argparse

import cv2
import numpy as np

EXPORT_SCALE = 0.5
# card crop, phone yaw sign, card center and width on the board
JOBS = [('d_pin', 'neg', (520, 1403), 880), ('d_reminder', 'pos', (540, 1284), 860),
        ('d_week', 'neg', (540, 1398), 960), ('d_repeat', 'pos', (540, 1428), 980),
        ('d_layoutcard', 'neg', (540, 1395), 860), ('d_accent', 'pos', (540, 1483), 940)]


def homography(path):
    """Screenshot px -> board px, fitted from the calibration markers."""
    im = cv2.imread(path)
    b, g, r = cv2.split(im.astype(int))
    mask = ((r > 200) & (g < 80) & (b < 80)).astype(np.uint8)
    _, _, stats, cents = cv2.connectedComponentsWithStats(mask)
    pts = sorted((c for c, s in zip(cents[1:], stats[1:]) if s[cv2.CC_STAT_AREA] > 20), key=lambda p: p[1])
    if not pts or len(pts) % 5:
        raise SystemExit(f'{path}: expected full rows of 5 markers, found {len(pts)}')
    src, dst = [], []
    for row_i in range(len(pts) // 5):
        for col_i, p in enumerate(sorted(pts[row_i * 5:row_i * 5 + 5], key=lambda p: p[0])):
            src.append((140 + col_i * 250, 180 + row_i * 250))
            dst.append(p / EXPORT_SCALE)
    H, _ = cv2.findHomography(np.float32(src), np.float32(dst), 0)
    err = np.abs(cv2.perspectiveTransform(np.float32(src)[None], H)[0] - np.float32(dst)).max()
    print(f'{path}: {len(pts)} markers, max fit error {err:.2f} px')
    return H


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--cal-pos', required=True)
    ap.add_argument('--cal-neg', required=True)
    ap.add_argument('--cards', required=True)
    a = ap.parse_args()
    Hs = {'pos': homography(a.cal_pos), 'neg': homography(a.cal_neg)}
    for card, k, (cx, cy), width in JOBS:
        crop = cv2.imread(f'{a.cards}/{card}.png', cv2.IMREAD_UNCHANGED)
        h, w = crop.shape[:2]
        corners = np.float32([[0, 0], [w, 0], [w, h], [0, h]])
        # screen point under the card's shown center; the card is an enlarged patch of screen there
        u, v = cv2.perspectiveTransform(np.float32([[[cx, cy]]]), np.linalg.inv(Hs[k]))[0][0]
        scale = 1.0
        for _ in range(6):
            F = Hs[k] @ np.array([[scale, 0, u - scale * w / 2], [0, scale, v - scale * h / 2], [0, 0, 1]])
            q = cv2.perspectiveTransform(corners[None], F)[0]
            scale *= width / (q[:, 0].max() - q[:, 0].min())
        F = Hs[k] @ np.array([[scale, 0, u - scale * w / 2], [0, scale, v - scale * h / 2], [0, 0, 1]])
        q = cv2.perspectiveTransform(corners[None], F)[0]
        bx, by = np.floor(q.min(0)).astype(int)
        ex, ey = np.ceil(q.max(0)).astype(int)
        F = np.array([[1, 0, -bx], [0, 1, -by], [0, 0, 1]]) @ F
        out = cv2.warpPerspective(crop, F, (ex - bx, ey - by), flags=cv2.INTER_CUBIC,
                                  borderMode=cv2.BORDER_CONSTANT, borderValue=(0, 0, 0, 0))
        cv2.imwrite(f'{a.cards}/w_{card}.png', out)
        print(f'{card}: place x={bx} y={by} w={ex - bx} h={ey - by}')


if __name__ == '__main__':
    main()
