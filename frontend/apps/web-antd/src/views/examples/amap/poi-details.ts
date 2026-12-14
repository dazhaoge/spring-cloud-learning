import type { PoiDetails } from './amap-sdk';

interface WebPoi {
  adname?: unknown;
  address?: unknown;
  business?: {
    alias?: unknown;
    business_area?: unknown;
    cost?: unknown;
    opentime_today?: unknown;
    opentime_week?: unknown;
    rating?: unknown;
    tag?: unknown;
    tel?: unknown;
  };
  children?: { name?: unknown }[];
  indoor?: { truefloor?: unknown };
  name?: unknown;
  photos?: { title?: unknown; url?: unknown }[];
  type?: unknown;
}

function text(value: unknown): string {
  return typeof value === 'string' ? value.trim() : '';
}

function photoUrl(value: unknown): string {
  const url = text(value);
  if (!url) return '';
  try {
    const parsed = new URL(url);
    if (
      parsed.protocol === 'http:' &&
      parsed.hostname === 'store.is.autonavi.com'
    ) {
      parsed.protocol = 'https:';
    }
    return parsed.protocol === 'https:' ? parsed.href : '';
  } catch {
    return '';
  }
}

export async function fetchRichPoiDetails(
  id: string,
  signal: AbortSignal,
): Promise<PoiDetails | undefined> {
  if (import.meta.env.DEV && import.meta.env.VITE_AMAP_DETAILS_READY !== 'true')
    return undefined;
  const response = await fetch(`/_AMapDetails?${new URLSearchParams({ id })}`, {
    signal,
  });
  if (!response.ok || !response.headers.get('content-type')?.includes('json'))
    return undefined;
  const result = (await response.json()) as {
    status?: string;
    pois?: WebPoi[];
  };
  const poi = result.status === '1' ? result.pois?.[0] : undefined;
  if (!poi) return undefined;
  const business = poi.business;
  const photos = Array.isArray(poi.photos)
    ? poi.photos.flatMap((photo) => {
        const url = photoUrl(photo.url);
        return url ? [{ title: text(photo.title), url }] : [];
      })
    : [];
  return {
    address: text(poi.address),
    alias: text(business?.alias),
    area: text(business?.business_area) || text(poi.adname),
    categories: text(poi.type),
    children: Array.isArray(poi.children)
      ? poi.children.map((child) => text(child.name)).filter(Boolean)
      : [],
    cost: text(business?.cost),
    floor: text(poi.indoor?.truefloor),
    hours: text(business?.opentime_week),
    name: text(poi.name),
    photos,
    rating: text(business?.rating),
    tag: text(business?.tag),
    tel: text(business?.tel),
    todayHours: text(business?.opentime_today),
  };
}
