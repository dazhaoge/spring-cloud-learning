import AMapLoader from '@amap/amap-jsapi-loader';

export type Point = [number, number];
export type MapMode = '2d' | '3d' | 'satellite';
export type TravelMode = 'bus' | 'car' | 'ride' | 'walk';

interface LngLat {
  getLat: () => number;
  getLng: () => number;
}

export interface District {
  adcode: string;
  center: LngLat;
  boundaries?: LngLat[][];
  districtList?: District[];
  level: string;
  name: string;
}

export interface SearchTip {
  address: string;
  district: string;
  id?: string;
  location?: LngLat | string;
  name: string;
}

export interface PoiDetails {
  address?: string;
  alias?: string;
  area?: string;
  categories?: string;
  children?: string[];
  cost?: string;
  floor?: string;
  hours?: string;
  name?: string;
  photos?: { title: string; url: string }[];
  rating?: string;
  tag?: string;
  tel?: string;
  todayHours?: string;
  type?: string;
}

interface AddressComponent {
  adcode: string;
  city?: string;
  district?: string;
  province: string;
}

interface RouteStep {
  instruction: string;
  path: LngLat[];
}

export interface MapRoute {
  distance: number;
  steps: RouteStep[];
  time: number;
}

type Callback<T> = (status: string, result: string | T) => void;
type Constructor<T> = new (options?: Record<string, unknown>) => T;
type RouteService<T> = Constructor<{
  search: (start: Point, end: Point, cb: Callback<T>) => void;
}>;
interface TransitPlan {
  distance: number;
  time: number;
  segments: { instruction: string; transit?: { path?: LngLat[] } }[];
}

interface MapOverlay {
  getOptions: () => Record<string, unknown>;
}
interface MapMarker extends MapOverlay {
  on: (name: 'click', callback: () => void) => void;
}

interface MapInstance {
  add: (overlay: MapOverlay[]) => void;
  destroy: () => void;
  getCenter: () => LngLat;
  getZoom: () => number;
  lngLatToContainer: (point: Point) => { x: number; y: number };
  on: (
    name:
      | 'click'
      | 'hotspotclick'
      | 'complete'
      | 'mapmove'
      | 'moveend'
      | 'zoomchange'
      | 'zoomend'
      | 'rotatechange'
      | 'pitchchange',
    callback: (event: { id?: string; lnglat?: LngLat; name?: string }) => void,
  ) => void;
  remove: (overlay: MapOverlay[]) => void;
  setFitView: (overlays: MapOverlay[]) => void;
  setStatus: (status: { scrollWheel: boolean }) => void;
  setZoomAndCenter: (zoom: number, center: Point, immediately?: boolean) => void;
}

interface AMapApi {
  convertFrom: (
    point: Point,
    type: 'gps',
    cb: Callback<{ locations: LngLat[] }>,
  ) => void;
  AutoComplete: Constructor<{
    search: (query: string, cb: Callback<{ tips: SearchTip[] }>) => void;
  }>;
  DistrictSearch: Constructor<{
    search: (code: string, cb: Callback<{ districtList: District[] }>) => void;
  }>;
  Driving: Constructor<{
    search: (
      start: Point,
      end: Point,
      options: { waypoints: Point[] },
      cb: Callback<{ routes: MapRoute[] }>,
    ) => void;
  }>;
  Walking: RouteService<{ routes: MapRoute[] }>;
  Riding: RouteService<{
    routes: { distance: number; rides: RouteStep[]; time: number }[];
  }>;
  Transfer: RouteService<{ plans: TransitPlan[] }>;
  Geocoder: Constructor<{
    getAddress: (
      point: Point,
      cb: Callback<{
        regeocode: {
          addressComponent: AddressComponent;
          formattedAddress: string;
        };
      }>,
    ) => void;
    getLocation: (
      address: string,
      cb: Callback<{ geocodes: { location: LngLat }[] }>,
    ) => void;
  }>;
  Map: new (
    element: HTMLElement,
    options: Record<string, unknown>,
  ) => MapInstance;
  Marker: Constructor<MapMarker>;
  PlaceSearch: Constructor<{
    getDetails: (
      id: string,
      callback: Callback<{ poiList: { pois: PoiDetails[] } }>,
    ) => void;
  }>;
  Polygon: Constructor<MapOverlay>;
  Polyline: Constructor<MapOverlay>;
  TileLayer: {
    RoadNet: Constructor<MapOverlay>;
    Satellite: Constructor<MapOverlay>;
  };
}

export function coordinates(point: LngLat): Point {
  return [point.getLng(), point.getLat()];
}

export function tipCoordinates(
  location: SearchTip['location'],
): Point | undefined {
  if (!location) return undefined;
  if (typeof location !== 'string') return coordinates(location);
  const [lng, lat] = location.split(',').map(Number);
  if (
    lng !== undefined &&
    lat !== undefined &&
    Number.isFinite(lng) &&
    Number.isFinite(lat)
  ) {
    return [lng, lat];
  }
  return undefined;
}

function query<T>(
  run: (callback: Callback<T>) => void,
  allowEmpty = false,
): Promise<T | undefined> {
  return new Promise((resolve, reject) => {
    const timeout = window.setTimeout(
      () => reject(new Error('高德地图请求超时，请重试')),
      12_000,
    );
    try {
      run((status, result) => {
        window.clearTimeout(timeout);
        if (status === 'complete' && typeof result !== 'string')
          resolve(result);
        else if (status === 'no_data' && allowEmpty) resolve(undefined);
        else
          reject(
            new Error(typeof result === 'string' ? result : '高德地图请求失败'),
          );
      });
    } catch (error) {
      window.clearTimeout(timeout);
      reject(error);
    }
  });
}

export async function loadMap() {
  const key = String(import.meta.env.VITE_AMAP_JSAPI_KEY ?? '').trim();
  if (!key) throw new Error('请先配置 VITE_AMAP_JSAPI_KEY');
  if (import.meta.env.DEV && import.meta.env.VITE_AMAP_PROXY_READY !== 'true') {
    throw new Error(
      '请在本地 .env.local 填写 AMAP_SECURITY_JS_CODE，然后重启前端',
    );
  }
  Object.assign(window, {
    _AMapSecurityConfig: {
      serviceHost: new URL('/_AMapService', window.location.origin).href,
    },
  });
  const sdk = (await AMapLoader.load({
    key,
    version: '2.0',
    plugins: [
      'AMap.AutoComplete',
      'AMap.DistrictSearch',
      'AMap.Driving',
      'AMap.Geocoder',
      'AMap.PlaceSearch',
      'AMap.Walking',
      'AMap.Riding',
      'AMap.Transfer',
    ],
  })) as AMapApi;
  const geocoder = new sdk.Geocoder();
  const autocomplete = new sdk.AutoComplete();
  const places = new sdk.PlaceSearch({ extensions: 'all' });
  const districtSearch = new sdk.DistrictSearch({
    extensions: 'base',
    subdistrict: 1,
  });
  const districtBoundary = new sdk.DistrictSearch({
    extensions: 'all',
    subdistrict: 0,
  });
  const driving = new sdk.Driving({ hideMarkers: true });
  const walking = new sdk.Walking();
  const riding = new sdk.Riding();

  return {
    async fromGps(point: Point) {
      const result = await query<{ locations: LngLat[] }>((cb) =>
        sdk.convertFrom(point, 'gps', cb),
      );
      const location = result?.locations[0];
      if (!location) throw new Error('无法转换定位坐标');
      return coordinates(location);
    },
    createMap(
      element: HTMLElement,
      mode: MapMode,
      center: Point,
      zoom: number,
    ) {
      const options: Record<string, unknown> = {
        center,
        isHotspot: true,
        zoom,
        viewMode: mode === '3d' ? '3D' : '2D',
      };
      if (mode === '3d') options.pitch = 45;
      if (mode === 'satellite')
        options.layers = [
          new sdk.TileLayer.Satellite(),
          new sdk.TileLayer.RoadNet(),
        ];
      return new sdk.Map(element, options);
    },
    async districts(code: string) {
      const result = await query<{ districtList: District[] }>((cb) =>
        districtSearch.search(code, cb),
      );
      return result?.districtList[0]?.districtList ?? [];
    },
    async districtOutlines(code: string) {
      const result = await query<{ districtList: District[] }>(
        (callback) => districtBoundary.search(code, callback),
        true,
      );
      const rings = result?.districtList[0]?.boundaries ?? [];
      return rings
        .filter((ring) => ring.length >= 3)
        .map(
          (path) =>
            new sdk.Polygon({
              path,
              strokeColor: '#1677ff',
              strokeStyle: 'dashed',
              strokeDasharray: [5, 4],
              strokeWeight: 2,
              fillColor: '#1677ff',
              fillOpacity: 0.08,
              bubble: true,
            }),
        );
    },
    async poiDetails(id: string) {
      const result = await query<{ poiList: { pois: PoiDetails[] } }>(
        (callback) => places.getDetails(id, callback),
        true,
      );
      return result?.poiList.pois[0];
    },
    async forward(address: string) {
      const result = await query<{ geocodes: { location: LngLat }[] }>((cb) =>
        geocoder.getLocation(address, cb),
      );
      const location = result?.geocodes[0]?.location;
      if (!location) throw new Error('找不到这个地址的坐标');
      return coordinates(location);
    },
    marker(position: Point, title: string) {
      return new sdk.Marker({ position, title, bubble: false });
    },
    async reverse(point: Point) {
      const result = await query<{
        regeocode: {
          addressComponent: AddressComponent;
          formattedAddress: string;
        };
      }>((cb) => geocoder.getAddress(point, cb));
      if (!result?.regeocode?.formattedAddress)
        throw new Error('此坐标没有匹配的地址');
      return result.regeocode;
    },
    async route(
      start: Point,
      end: Point,
      mode: TravelMode,
      city?: string,
      waypoints: Point[] = [],
    ): Promise<MapRoute> {
      if (mode === 'bus') {
        if (!city) throw new Error('无法确定公交规划所在城市');
        const transfer = new sdk.Transfer({ city });
        const result = await query<{ plans: TransitPlan[] }>((cb) =>
          transfer.search(start, end, cb),
        );
        const plan = result?.plans[0];
        if (!plan) throw new Error('未找到同城公共交通路线');
        return {
          distance: plan.distance,
          time: plan.time,
          steps: plan.segments.map(({ instruction, transit }) => ({
            instruction,
            path: transit?.path ?? [],
          })),
        };
      }
      if (mode === 'ride') {
        const result = await query<{
          routes: { distance: number; rides: RouteStep[]; time: number }[];
        }>((cb) => riding.search(start, end, cb));
        const route = result?.routes[0];
        if (!route) throw new Error('未找到骑行路线');
        return {
          distance: route.distance,
          steps: route.rides,
          time: route.time,
        };
      }
      const result = await query<{ routes: MapRoute[] }>((cb) => {
        if (mode === 'walk') walking.search(start, end, cb);
        else driving.search(start, end, { waypoints }, cb);
      });
      const route = result?.routes[0];
      if (!route) throw new Error('未找到可用的路线');
      return route;
    },
    routeLine(route: MapRoute) {
      return new sdk.Polyline({
        path: route.steps.flatMap((step) => step.path),
        strokeColor: '#1677ff',
        strokeWeight: 6,
        strokeOpacity: 0.9,
      });
    },
    async suggestions(term: string) {
      const result = await query<{ tips: SearchTip[] }>(
        (cb) => autocomplete.search(term, cb),
        true,
      );
      return result?.tips ?? [];
    },
  };
}

export type MapSdk = Awaited<ReturnType<typeof loadMap>>;
export type { MapInstance, MapOverlay };
