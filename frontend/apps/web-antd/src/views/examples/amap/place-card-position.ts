export interface Bounds {
  bottom: number;
  left: number;
  right: number;
  top: number;
}

interface PixelPoint {
  x: number;
  y: number;
}

const EDGE = 12;
const OBSTACLE_GAP = 8;

function clamp(value: number, min: number, max: number) {
  return Math.min(max, Math.max(min, value));
}

function withoutObstacle(area: Bounds, obstacle: Bounds): Bounds[] {
  const left = obstacle.left - OBSTACLE_GAP;
  const right = obstacle.right + OBSTACLE_GAP;
  const top = obstacle.top - OBSTACLE_GAP;
  const bottom = obstacle.bottom + OBSTACLE_GAP;
  if (
    right <= area.left ||
    left >= area.right ||
    bottom <= area.top ||
    top >= area.bottom
  ) {
    return [area];
  }
  return [
    { ...area, right: left },
    { ...area, left: right },
    { ...area, bottom: top },
    { ...area, top: bottom },
  ].filter((part) => part.right > part.left && part.bottom > part.top);
}

export function positionPlaceCard(
  anchor: PixelPoint,
  mapWidth: number,
  mapHeight: number,
  cardHeight: number,
  obstacles: Bounds[],
) {
  if (
    anchor.x < 0 ||
    anchor.x > mapWidth ||
    anchor.y < 0 ||
    anchor.y > mapHeight
  ) {
    return undefined;
  }
  const bounds = {
    left: EDGE,
    top: EDGE,
    right: mapWidth - EDGE,
    bottom: mapHeight - 28,
  };
  const width = Math.min(320, bounds.right - bounds.left);
  if (width <= 0 || bounds.bottom <= bounds.top || cardHeight <= 0)
    return undefined;
  const { x, y } = anchor;
  const spaces = [
    {
      area: { ...bounds, bottom: Math.min(bounds.bottom, y - 32) },
      side: 'above',
    },
    { area: { ...bounds, top: Math.max(bounds.top, y + 12) }, side: 'below' },
    { area: { ...bounds, left: Math.max(bounds.left, x + 16) }, side: 'right' },
    {
      area: { ...bounds, right: Math.min(bounds.right, x - 16) },
      side: 'left',
    },
  ];

  const candidates = spaces.flatMap(({ area, side }) => {
    let available = [area];
    for (const obstacle of obstacles) {
      available = available.flatMap((item) => withoutObstacle(item, obstacle));
    }
    return available.flatMap((item) => {
      const cardWidth = Math.min(width, item.right - item.left);
      const maxHeight = Math.min(cardHeight, item.bottom - item.top);
      if (
        cardWidth < Math.min(180, width) ||
        maxHeight < Math.min(80, cardHeight)
      )
        return [];

      const left = clamp(x - cardWidth / 2, item.left, item.right - cardWidth);
      const top = clamp(y - maxHeight / 2, item.top, item.bottom - maxHeight);
      const dx = x - clamp(x, left, left + cardWidth);
      const dy = y - clamp(y, top, top + maxHeight);
      return [
        {
          left,
          top,
          maxHeight,
          width: cardWidth,
          side,
          score:
            (cardWidth * maxHeight) / (width * cardHeight) -
            Math.hypot(dx, dy) / 1000,
        },
      ];
    });
  });
  return candidates.toSorted((first, second) => second.score - first.score)[0];
}
