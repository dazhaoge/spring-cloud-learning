<script setup lang="ts">
import type {
  MapInstance,
  MapMode,
  MapOverlay,
  MapRoute,
  MapSdk,
  Point,
  PoiDetails,
  SearchTip,
  TravelMode,
} from './amap-sdk';
import type { RegionOption } from './use-districts';

import {
  computed,
  onMounted,
  onUnmounted,
  shallowRef,
  useTemplateRef,
  watch,
} from 'vue';

import { createIconifyIcon } from '@vben/icons';

import {
  Alert,
  Button,
  Card,
  Cascader,
  Dropdown,
  Input,
  Menu,
  MenuItem,
  Spin,
} from 'ant-design-vue';

import { coordinates, loadMap, tipCoordinates } from './amap-sdk';
import PlaceDetailCard from './place-detail-card.vue';
import { positionPlaceCard } from './place-card-position';
import PlaceSearch from './place-search.vue';
import { fetchRichPoiDetails } from './poi-details';
import { useDistricts } from './use-districts';

type WaypointId = `via-${number}`;
type Target = 'address' | 'end' | 'start' | WaypointId;
type Endpoint = Exclude<Target, 'address'>;
interface Location {
  city: string;
  name: string;
  point: Point;
  title?: string;
}
interface Waypoint {
  id: WaypointId;
  place?: Location;
}

const MAX_WAYPOINTS = 16;
// Reserve room for photos and metadata before the detail request completes.
const PLACE_CARD_LAYOUT_HEIGHT = 400;

const container = useTemplateRef<HTMLDivElement>('mapElement');
const searchBar = useTemplateRef<HTMLDivElement>('searchBar');
const mapControls = useTemplateRef<HTMLDivElement>('mapControls');
const mode = shallowRef<MapMode>('2d');
const target = shallowRef<Target>('address');
const navigating = computed(() => target.value !== 'address');
const layerMenuOpen = shallowRef(false);
const ready = shallowRef(false);
const loading = shallowRef(true);
const locating = shallowRef(false);
const configError = shallowRef('');
const actionError = shallowRef('');
const address = shallowRef<Location>();
const placeDetails = shallowRef<PoiDetails>();
const placeDetailsPending = shallowRef(false);
const placeCardOpen = shallowRef(false);
const cardPosition = shallowRef<ReturnType<typeof positionPlaceCard>>();
const cardStyle = computed(() => {
  const position = cardPosition.value;
  if (!position) return { visibility: 'hidden' } as const;
  return {
    left: `${position.left}px`,
    top: `${position.top}px`,
    width: `${position.width}px`,
    height: `${position.maxHeight}px`,
  };
});
const start = shallowRef<Location>();
const end = shallowRef<Location>();
const waypoints = shallowRef<Waypoint[]>([]);
const route = shallowRef<MapRoute>();
const travelMode = shallowRef<TravelMode>('car');
const editing = shallowRef<Partial<Record<Endpoint, boolean>>>({
  end: false,
  start: false,
});
const planning = shallowRef(false);
const regionPath = shallowRef<RegionOption[]>([]);
const detail = shallowRef('');
const { children, findPath, initialize, regions } = useDistricts();

let sdk: MapSdk | undefined;
let mapInstance: MapInstance | undefined;
let cardFrame: number | undefined;
let placeDetailsRequest: AbortController | undefined;
let districtOutlines: MapOverlay[] = [];
let outlineVersion = 0;
let pointClickTimer: ReturnType<typeof setTimeout> | undefined;
let lastHotspotClick = 0;
let lastView: { center: Point; zoom: number } = {
  center: [108.949, 34.261],
  zoom: 13,
};
let nextWaypointId = 0;
let overlays: MapOverlay[] = [];
const selectionVersion: Record<Target, number> = {
  address: 0,
  end: 0,
  start: 0,
};
let routeVersion = 0;
let disposed = false;
let districtsReady: Promise<void> = Promise.resolve();

const mapModes = [
  { icon: createIconifyIcon('lucide:map'), label: '2D 地图', value: '2d' },
  { icon: createIconifyIcon('lucide:boxes'), label: '3D 地图', value: '3d' },
  {
    icon: createIconifyIcon('lucide:satellite'),
    label: '卫星图',
    value: 'satellite',
  },
] as const;
const activeLayer = computed(
  () => mapModes.find(({ value }) => value === mode.value) ?? mapModes[0],
);
const LayersIcon = createIconifyIcon('lucide:layers');
const LocateIcon = createIconifyIcon('lucide:locate-fixed');
const SearchIcon = createIconifyIcon('lucide:search');
const RouteIcon = createIconifyIcon('lucide:signpost');
const CloseIcon = createIconifyIcon('lucide:x');
const SwapIcon = createIconifyIcon('lucide:arrow-down-up');
const PlusIcon = createIconifyIcon('lucide:circle-plus');
const travelModes = [
  { icon: createIconifyIcon('lucide:car-front'), label: '驾车', value: 'car' },
  { icon: createIconifyIcon('lucide:bus-front'), label: '公交', value: 'bus' },
  {
    icon: createIconifyIcon('lucide:footprints'),
    label: '步行',
    value: 'walk',
  },
  { icon: createIconifyIcon('lucide:bike'), label: '骑行', value: 'ride' },
] as const;
const canPlan = computed(
  () =>
    ready.value &&
    start.value &&
    end.value &&
    !editing.value.start &&
    !editing.value.end &&
    activeWaypoints.value.every(({ id, place }) => place && !editing.value[id]),
);
const activeWaypoints = computed(() =>
  travelMode.value === 'car' ? waypoints.value : [],
);
const mapPickLabel = computed(() => {
  if (target.value === 'start') return '起点';
  if (target.value === 'end') return '终点';
  const index = activeWaypoints.value.findIndex(
    ({ id }) => id === target.value,
  );
  return index === -1 ? '起点' : `途经点 ${index + 1}`;
});
const regionValues = computed(() => regionPath.value.map(({ value }) => value));
const regionName = computed(() =>
  [
    ...new Set(
      regionPath.value
        .map(({ label }) => label)
        .filter((label) => label !== '省直辖区县'),
    ),
  ].join(''),
);
const fullAddress = computed(() =>
  detail.value.startsWith(regionName.value)
    ? detail.value
    : regionName.value + detail.value,
);
const navigationUrl = computed(() => {
  if (!canPlan.value || !start.value || !end.value) return '';
  if (activeWaypoints.value.length > 1) return '';
  const url = new URL('https://uri.amap.com/navigation');
  const params = new URLSearchParams({
    from: start.value.point.join(','),
    to: end.value.point.join(','),
    mode: travelMode.value,
    coordinate: 'gaode',
    callnative: '1',
  });
  const via = activeWaypoints.value[0]?.place;
  if (via) params.set('via', via.point.join(','));
  url.search = params.toString();
  return url.href;
});

function report(error: unknown, fallback: string) {
  const reason = error instanceof Error ? error.message : '';
  actionError.value = reason ? `${fallback}（${reason}）` : fallback;
}

function advanceSelection(kind: Target) {
  const version = (selectionVersion[kind] ?? 0) + 1;
  selectionVersion[kind] = version;
  return version;
}

function renderOverlays(fit = false) {
  if (!mapInstance || !sdk) return;
  if (overlays.length > 0) mapInstance.remove(overlays);
  const next = [...districtOutlines];
  if (address.value) {
    const marker = sdk.marker(
      address.value.point,
      address.value.title ?? '选中地址',
    );
    marker.on('click', openPlaceCard);
    next.push(marker);
  }
  if (start.value) next.push(sdk.marker(start.value.point, '起点'));
  if (end.value) next.push(sdk.marker(end.value.point, '终点'));
  for (const [index, { place }] of activeWaypoints.value.entries()) {
    if (place) next.push(sdk.marker(place.point, `途经点 ${index + 1}`));
  }
  const line = route.value ? sdk.routeLine(route.value) : undefined;
  if (line) next.push(line);
  overlays = next;
  if (overlays.length > 0) mapInstance.add(overlays);
  if (fit && line) mapInstance.setFitView([line]);
}

function setPlaceCardHovered(hovered: boolean) {
  mapInstance?.setStatus({ scrollWheel: !hovered });
}

function updatePlaceCardPosition() {
  if (cardFrame !== undefined || !placeCardOpen.value) return;
  cardFrame = requestAnimationFrame(() => {
    cardFrame = undefined;
    const map = container.value;
    if (!mapInstance || !map || !address.value || !placeCardOpen.value)
      return;
    const point = mapInstance.lngLatToContainer(address.value.point);
    if (!point || !Number.isFinite(point.x) || !Number.isFinite(point.y))
      return;
    const mapRect = map.getBoundingClientRect();
    const obstacles = [searchBar.value, mapControls.value].flatMap(
      (element) => {
        if (!element) return [];
        const rect = element.getBoundingClientRect();
        return [
          {
            left: rect.left - mapRect.left,
            top: rect.top - mapRect.top,
            right: rect.right - mapRect.left,
            bottom: rect.bottom - mapRect.top,
          },
        ];
      },
    );
    const previous = cardPosition.value;
    cardPosition.value = positionPlaceCard(
      point,
      map.clientWidth,
      map.clientHeight,
      PLACE_CARD_LAYOUT_HEIGHT,
      obstacles,
    );
    if (previous && !cardPosition.value) setPlaceCardHovered(false);
  });
}

function closePlaceCard() {
  placeCardOpen.value = false;
  cardPosition.value = undefined;
  setPlaceCardHovered(false);
}

function openPlaceCard() {
  if (!address.value || navigating.value) return;
  placeCardOpen.value = true;
  updatePlaceCardPosition();
}

async function showDistrictOutline(code: string) {
  const version = ++outlineVersion;
  try {
    const shapes = await sdk?.districtOutlines(code);
    if (disposed || version !== outlineVersion || !shapes?.length) return;
    districtOutlines = shapes;
    renderOverlays();
    mapInstance?.setFitView(shapes);
  } catch (error) {
    if (!disposed && version === outlineVersion)
      report(error, '行政区边界暂不可用');
  }
}

function clearPlaceDecorations() {
  closePlaceCard();
  placeDetailsRequest?.abort();
  placeDetailsPending.value = false;
  placeDetails.value = undefined;
  outlineVersion++;
  districtOutlines = [];
}

async function loadPlaceDetails(sdk: MapSdk, id: string, place: Location) {
  const request = new AbortController();
  placeDetailsRequest = request;
  placeDetailsPending.value = true;
  try {
    const signal = AbortSignal.any([request.signal, AbortSignal.timeout(8000)]);
    let details = await fetchRichPoiDetails(id, signal).catch(() => undefined);
    if (request.signal.aborted) return;
    details ??= await sdk.poiDetails(id);
    if (!disposed && address.value === place) placeDetails.value = details;
  } catch {
    // The resolved address is still available when this POI has no details.
  } finally {
    if (placeDetailsRequest === request && !disposed) {
      placeDetailsPending.value = false;
      placeDetailsRequest = undefined;
    }
  }
}

function mountMap() {
  if (!sdk || !container.value) return;
  clearTimeout(pointClickTimer);
  if (mapInstance) {
    const position = mapInstance.getCenter();
    const zoom = mapInstance.getZoom();
    if (position && Number.isFinite(zoom)) {
      const center = coordinates(position);
      if (center.every((coordinate) => Number.isFinite(coordinate))) {
        lastView = { center, zoom };
      }
    }
    mapInstance.destroy();
  }
  mapInstance = undefined;
  overlays = [];
  mapInstance = sdk.createMap(
    container.value,
    mode.value,
    lastView.center,
    lastView.zoom,
  );
  const viewEvents = [
    'complete',
    'mapmove',
    'moveend',
    'zoomchange',
    'zoomend',
    'rotatechange',
    'pitchchange',
  ] as const;
  for (const event of viewEvents)
    mapInstance.on(event, updatePlaceCardPosition);
  mapInstance.on('click', ({ lnglat }) => {
    const kind = target.value;
    if (!lnglat || Date.now() - lastHotspotClick < 100) return;
    clearTimeout(pointClickTimer);
    pointClickTimer = setTimeout(() => {
      void pickPoint(coordinates(lnglat), advanceSelection(kind), kind);
    }, 0);
  });
  mapInstance.on('hotspotclick', ({ id, lnglat, name }) => {
    if (!lnglat) return;
    lastHotspotClick = Date.now();
    clearTimeout(pointClickTimer);
    const kind = target.value;
    void pickPoint(coordinates(lnglat), advanceSelection(kind), kind, false, {
      id,
      name,
    });
  });
  renderOverlays();
  updatePlaceCardPosition();
}

function resetRoute() {
  routeVersion++;
  route.value = undefined;
  planning.value = false;
}

async function pickPoint(
  point: Point,
  version: number,
  kind: Target,
  move = false,
  poi?: { id?: string; name?: string },
) {
  if (!sdk || version !== selectionVersion[kind] || disposed) return;
  actionError.value = '';
  try {
    const resolved = await sdk.reverse(point);
    if (version !== selectionVersion[kind] || disposed) return;
    const { adcode, city, province } = resolved.addressComponent;

    const cityName = typeof city === 'string' && city.trim() ? city : province;
    const location: Location = {
      city: cityName,
      name: resolved.formattedAddress,
      point,
      title: poi?.name || undefined,
    };
    if (kind === 'address') {
      await districtsReady;
      const path = await findPath(sdk, adcode, cityName);
      if (version !== selectionVersion[kind] || disposed) return;
      regionPath.value = path;
      const prefix = regionName.value;

      detail.value =
        prefix && resolved.formattedAddress.startsWith(prefix)
          ? resolved.formattedAddress.slice(prefix.length)
          : resolved.formattedAddress;
      clearPlaceDecorations();
      address.value = location;
      if (poi?.name) {
        const area = path.find((item) => item.district.name === poi.name);
        if (area) void showDistrictOutline(area.district.adcode);
      }
      if (poi?.id) void loadPlaceDetails(sdk, poi.id, location);
    } else {
      resetRoute();
      if (kind === 'start') start.value = location;
      else if (kind === 'end') end.value = location;
      else
        waypoints.value = waypoints.value.map((item) =>
          item.id === kind ? { ...item, place: location } : item,
        );
      editing.value = { ...editing.value, [kind]: false };
    }
    if (move) mapInstance?.setZoomAndCenter(16, point, kind === 'address');
    renderOverlays();
    if (kind === 'address') openPlaceCard();
  } catch (error) {
    if (version === selectionVersion[kind] && !disposed)
      report(error, '地址解析失败');
  }
}

async function selectSuggestion(tip: SearchTip, kind: Target) {
  if (!sdk) return;
  const version = advanceSelection(kind);
  try {
    const point =
      tipCoordinates(tip.location) ??
      (await sdk.forward(
        [tip.district, tip.address, tip.name].filter(Boolean).join(''),
      ));
    await pickPoint(point, version, kind, true, tip);
  } catch (error) {
    if (version === selectionVersion[kind] && !disposed)
      report(error, '无法定位搜索结果');
  }
}

function editEndpoint(kind: Endpoint, changed: boolean) {
  advanceSelection(kind);
  editing.value = { ...editing.value, [kind]: changed };
  resetRoute();
  renderOverlays();
}

function swapEndpoints() {
  selectionVersion.start++;
  selectionVersion.end++;
  const previousStart = start.value;
  start.value = end.value;
  end.value = previousStart;
  waypoints.value = waypoints.value.toReversed();
  editing.value = { ...editing.value, end: false, start: false };
  resetRoute();
  renderOverlays();
}

function addWaypoint() {
  if (waypoints.value.length >= MAX_WAYPOINTS) return;
  const id: WaypointId = `via-${++nextWaypointId}`;
  selectionVersion[id] = 0;
  waypoints.value = [...waypoints.value, { id }];
  target.value = id;
  resetRoute();
  renderOverlays();
}

function removeWaypoint(id: WaypointId) {
  advanceSelection(id);
  editing.value = Object.fromEntries(
    Object.entries(editing.value).filter(([key]) => key !== id),
  );
  waypoints.value = waypoints.value.filter((item) => item.id !== id);
  if (target.value === id) target.value = 'end';
  resetRoute();
  renderOverlays();
}

function changeTravelMode(value: TravelMode) {
  if (value !== 'car') {
    for (const { id } of waypoints.value) advanceSelection(id);
    editing.value = { end: editing.value.end, start: editing.value.start };
    if (target.value !== 'start' && target.value !== 'end')
      target.value = 'start';
  }
  travelMode.value = value;
  resetRoute();
  renderOverlays();
  if (canPlan.value) void planRoute();
}

async function loadRegion(selected: unknown) {
  if (!sdk || !Array.isArray(selected)) return;
  const parent = selected.at(-1) as RegionOption | undefined;
  if (!parent) return;
  try {
    await children(sdk, parent, selected.length - 1);
  } catch (error) {
    if (!disposed) report(error, '加载行政区划失败');
  }
}

function changeArea(_value: unknown, selected: unknown) {
  selectionVersion.address++;
  const path = Array.isArray(selected) ? (selected as RegionOption[]) : [];
  regionPath.value = path;
  detail.value = '';
  address.value = undefined;
  clearPlaceDecorations();
  const region = path.at(-1);
  if (region?.district.center)
    mapInstance?.setZoomAndCenter(12, coordinates(region.district.center));
  renderOverlays();
  if (region) void showDistrictOutline(region.district.adcode);
}

async function locateAddress() {
  if (!sdk || !fullAddress.value.trim()) return;
  const version = ++selectionVersion.address;
  try {
    const point = await sdk.forward(fullAddress.value);
    await pickPoint(point, version, 'address', true);
  } catch (error) {
    if (version === selectionVersion.address && !disposed)
      report(error, '地址定位失败');
  }
}

async function locateMe() {
  if (!sdk || locating.value) return;
  if (!navigator.geolocation) {
    actionError.value = '当前浏览器环境无法获取定位，请使用地图选点或搜索地址';
    return;
  }
  const kind = target.value;
  const version = advanceSelection(kind);
  locating.value = true;
  try {
    const { coords } = await new Promise<GeolocationPosition>(
      (resolve, reject) => {
        navigator.geolocation.getCurrentPosition(resolve, reject, {
          maximumAge: 30_000,
          timeout: 8000,
        });
      },
    );
    if (disposed || version !== selectionVersion[kind]) return;
    const point = await sdk.fromGps([coords.longitude, coords.latitude]);
    if (disposed || version !== selectionVersion[kind]) return;
    mapInstance?.setZoomAndCenter(16, point);
    await pickPoint(point, version, kind);
  } catch {
    if (!disposed && version === selectionVersion[kind]) {
      actionError.value =
        '获取当前位置失败，请检查浏览器定位权限，或搜索地址手动选点';
    }
  } finally {
    if (!disposed) locating.value = false;
  }
}

function editDetail(value: string) {
  selectionVersion.address++;
  detail.value = value;
  address.value = undefined;
  clearPlaceDecorations();
  renderOverlays();
}

function useAddressFor(kind: 'end' | 'start') {
  if (!address.value) return;
  closePlaceCard();
  selectionVersion[kind]++;
  resetRoute();
  if (kind === 'start') start.value = address.value;
  else end.value = address.value;
  editing.value = { ...editing.value, [kind]: false };
  target.value = kind === 'start' ? 'end' : 'start';
  renderOverlays();
}

function toggleNavigation() {
  if (navigating.value) {
    selectionVersion.start++;
    selectionVersion.end++;
    for (const { id } of waypoints.value) advanceSelection(id);
    target.value = 'address';
    editing.value = { end: false, start: false };
    return;
  }
  selectionVersion.address++;
  closePlaceCard();
  target.value = start.value && !end.value ? 'end' : 'start';
}

function changeLayer(value: MapMode) {
  mode.value = value;
  layerMenuOpen.value = false;
}

async function planRoute() {
  if (!sdk || !canPlan.value || !start.value || !end.value) return;
  resetRoute();
  const version = routeVersion;
  renderOverlays();
  actionError.value = '';
  planning.value = true;
  try {
    if (travelMode.value === 'bus' && start.value.city !== end.value.city) {
      throw new Error('公交规划支持同城起终点');
    }
    const result = await sdk.route(
      start.value.point,
      end.value.point,
      travelMode.value,
      start.value.city,
      activeWaypoints.value.flatMap(({ place }) =>
        place ? [place.point] : [],
      ),
    );
    if (version !== routeVersion || disposed) return;
    route.value = result;
    renderOverlays(true);
  } catch (error) {
    if (version === routeVersion && !disposed) report(error, '路线规划失败');
  } finally {
    if (version === routeVersion) planning.value = false;
  }
}

watch(
  [container, searchBar, mapControls],
  ([map, search, controls], _previous, onCleanup) => {
    if (!map) return;
    const observer = new ResizeObserver(updatePlaceCardPosition);
    for (const element of [map, search, controls]) {
      if (element) observer.observe(element);
    }
    onCleanup(() => observer.disconnect());
    updatePlaceCardPosition();
  },
  { flush: 'post' },
);
watch(mode, () => {
  if (!ready.value) return;
  try {
    mountMap();
  } catch (error) {
    report(error, '地图视图切换失败');
  }
});

onMounted(async () => {
  try {
    sdk = await loadMap();
    if (disposed) return;
    mountMap();
    ready.value = true;
    districtsReady = initialize(sdk).catch((error: unknown) => {
      if (!disposed) report(error, '加载省市区失败，请检查高德 Key 和安全密钥');
    });
  } catch (error) {
    if (!disposed)
      configError.value =
        error instanceof Error ? error.message : String(error);
  } finally {
    if (!disposed) loading.value = false;
  }
});

onUnmounted(() => {
  disposed = true;
  if (cardFrame !== undefined) cancelAnimationFrame(cardFrame);
  placeDetailsRequest?.abort();
  clearTimeout(pointClickTimer);
  mapInstance?.destroy();
});
</script>

<template>
  <main class="space-y-4 p-4 md:p-6">
    <h1 class="text-2xl font-semibold text-foreground">高德地图</h1>
    <Alert
      v-if="configError"
      show-icon
      type="error"
      message="地图加载失败"
      :description="configError"
    />
    <Alert
      v-if="actionError"
      show-icon
      type="warning"
      :message="actionError"
      closable
      @close="actionError = ''"
    />

    <div class="grid items-start gap-4 xl:grid-cols-[minmax(0,1fr)_350px]">
      <section
        class="relative isolate rounded-xl border border-border bg-muted"
        aria-label="地图"
      >
        <div
          ref="mapElement"
          class="h-[65vh] min-h-[400px] w-full overflow-hidden rounded-xl"
          aria-label="高德地图选点区域"
        ></div>
        <div
          v-if="loading"
          class="pointer-events-none absolute inset-0 grid place-items-center"
        >
          <Spin tip="正在加载高德地图" />
        </div>

        <div
          v-if="!navigating"
          ref="searchBar"
          class="absolute left-3 top-3 z-10 flex w-[calc(100%-1.5rem)] max-w-sm items-center gap-2 rounded-xl border border-border bg-popover p-2 text-popover-foreground shadow-md sm:left-4 sm:top-4"
        >
          <SearchIcon
            class="ml-1 size-4 shrink-0 text-muted-foreground"
            aria-hidden="true"
          />
          <PlaceSearch
            :sdk="ready ? sdk : undefined"
            placeholder="搜索地点、道路或门牌号"
            class="flex-1"
            @picked="selectSuggestion($event, 'address')"
            @search-error="report($event, '搜索地址失败')"
          />
          <Button
            type="text"
            aria-label="打开路线规划"
            title="路线规划"
            :disabled="!ready"
            class="shrink-0"
            @click="toggleNavigation"
          >
            <template #icon><RouteIcon class="mx-auto size-4" /></template>
          </Button>
        </div>

        <section
          v-else
          aria-label="路线规划"
          class="absolute left-3 top-3 z-10 w-[calc(100%-1.5rem)] max-w-sm space-y-3 rounded-xl border border-border bg-popover p-3 text-popover-foreground shadow-md sm:left-4 sm:top-4"
        >
          <div class="flex items-center justify-between gap-1">
            <div
              class="flex min-w-0 flex-wrap gap-1"
              role="group"
              aria-label="出行方式"
            >
              <Button
                v-for="travel in travelModes"
                :key="travel.value"
                :type="travelMode === travel.value ? 'primary' : 'text'"
                :aria-pressed="travelMode === travel.value"
                :title="travel.label"
                @click="changeTravelMode(travel.value)"
              >
                <template #icon
                  ><component :is="travel.icon" class="size-4"
                /></template>
                {{ travel.label }}
              </Button>
            </div>
            <Button
              type="text"
              aria-label="关闭路线规划"
              title="关闭路线规划"
              @click="toggleNavigation"
            >
              <template #icon><CloseIcon class="size-4" /></template>
            </Button>
          </div>
          <div class="flex items-center gap-2">
            <div class="grid min-w-0 flex-1 gap-1 rounded-lg bg-muted/60 p-2">
              <div class="flex min-w-0 items-center gap-2">
                <span
                  class="size-2 shrink-0 rounded-full bg-emerald-500"
                  aria-hidden="true"
                ></span>
                <PlaceSearch
                  :sdk="ready ? sdk : undefined"
                  :selected="start?.name"
                  placeholder="请输入起点"
                  @focus="target = 'start'"
                  @editing="editEndpoint('start', $event)"
                  @picked="selectSuggestion($event, 'start')"
                  @search-error="report($event, '搜索起点失败')"
                />
              </div>
              <div
                v-if="activeWaypoints.length > 0"
                class="grid max-h-36 gap-1 overflow-y-auto"
              >
                <div
                  v-for="(waypoint, index) in activeWaypoints"
                  :key="waypoint.id"
                  class="flex min-w-0 items-center gap-2"
                >
                  <span
                    class="min-w-4 shrink-0 text-center text-xs font-medium text-primary"
                    aria-hidden="true"
                    >{{ index + 1 }}</span
                  >
                  <PlaceSearch
                    :sdk="ready ? sdk : undefined"
                    :selected="waypoint.place?.name"
                    :placeholder="`请输入途经点 ${index + 1}`"
                    @focus="target = waypoint.id"
                    @editing="editEndpoint(waypoint.id, $event)"
                    @picked="selectSuggestion($event, waypoint.id)"
                    @search-error="report($event, '搜索途经点失败')"
                  />
                  <Button
                    type="text"
                    size="small"
                    :aria-label="`删除途经点 ${index + 1}`"
                    title="删除途经点"
                    @click="removeWaypoint(waypoint.id)"
                  >
                    <template #icon><CloseIcon class="size-3.5" /></template>
                  </Button>
                </div>
              </div>
              <div class="flex min-w-0 items-center gap-2">
                <span
                  class="size-2 shrink-0 rounded-full bg-red-500"
                  aria-hidden="true"
                ></span>
                <PlaceSearch
                  :sdk="ready ? sdk : undefined"
                  :selected="end?.name"
                  placeholder="请输入终点"
                  @focus="target = 'end'"
                  @editing="editEndpoint('end', $event)"
                  @picked="selectSuggestion($event, 'end')"
                  @search-error="report($event, '搜索终点失败')"
                />
              </div>
            </div>
            <div class="flex shrink-0 items-center">
              <Button
                v-if="travelMode === 'car'"
                type="text"
                aria-label="添加途经点"
                :title="
                  waypoints.length >= MAX_WAYPOINTS
                    ? `最多添加 ${MAX_WAYPOINTS} 个途经点`
                    : '添加途经点'
                "
                :disabled="waypoints.length >= MAX_WAYPOINTS"
                @click="addWaypoint"
              >
                <template #icon><PlusIcon class="size-4" /></template>
              </Button>
              <Button
                type="text"
                aria-label="交换起点和终点"
                title="交换起终点"
                :disabled="!canPlan"
                @click="swapEndpoints"
              >
                <template #icon><SwapIcon class="size-4" /></template>
              </Button>
            </div>
          </div>
          <div class="flex flex-wrap items-center gap-2">
            <Button
              type="primary"
              :disabled="!canPlan"
              :loading="planning"
              @click="planRoute"
              >规划路线</Button
            >
            <Button
              v-if="navigationUrl"
              :href="navigationUrl"
              target="_blank"
              rel="noopener noreferrer"
              >打开高德导航</Button
            >
          </div>
          <p class="text-xs text-muted-foreground">
            点地图可设置{{ mapPickLabel }}
            <span v-if="activeWaypoints.length > 1"
              >· 多个途经点可在本页预览</span
            >
          </p>
        </section>

        <div
          ref="mapControls"
          class="absolute bottom-8 right-3 z-10 flex flex-col gap-2 sm:right-4"
        >
          <Button
            shape="circle"
            size="large"
            class="shadow-md"
            aria-label="定位到当前位置"
            title="定位到当前位置"
            :loading="locating"
            :disabled="!ready"
            @click="locateMe()"
          >
            <template #icon><LocateIcon class="mx-auto size-5" /></template>
          </Button>
          <Dropdown
            v-model:open="layerMenuOpen"
            :trigger="['click']"
            placement="topRight"
            :disabled="!ready"
          >
            <Button
              shape="circle"
              size="large"
              class="shadow-md"
              :aria-label="`切换地图图层，当前${activeLayer.label}`"
              :aria-expanded="layerMenuOpen"
              :title="`图层 · ${activeLayer.label}`"
              :disabled="!ready"
            >
              <template #icon><LayersIcon class="mx-auto size-5" /></template>
            </Button>
            <template #overlay>
              <Menu :selected-keys="[mode]" selectable>
                <MenuItem
                  v-for="layer in mapModes"
                  :key="layer.value"
                  @click="changeLayer(layer.value)"
                >
                  <template #icon
                    ><component :is="layer.icon" class="size-4"
                  /></template>
                  {{ layer.label }}
                </MenuItem>
              </Menu>
            </template>
          </Dropdown>
        </div>
        <div
          v-if="placeCardOpen && address && !navigating"
          :data-placement="cardPosition?.side"
          :style="cardStyle"
          class="place-card-anchor"
        >
          <PlaceDetailCard
            :key="address.point.join(',')"
            :address="address.name"
            :details="placeDetails"
            :pending="placeDetailsPending"
            :title="address.title"
            @close="closePlaceCard"
            @hover-change="setPlaceCardHovered"
            @use-address="useAddressFor"
          />
        </div>
      </section>

      <div class="space-y-4">
        <Card v-show="!navigating" title="地址" size="small">
          <div class="space-y-3">
            <Cascader
              :value="regionValues"
              :options="regions"
              :load-data="loadRegion"
              :disabled="!ready"
              class="w-full"
              placeholder="选择省 / 市 / 区"
              aria-label="省市区"
              @change="changeArea"
            />
            <Input
              :value="detail"
              :disabled="!ready"
              placeholder="街道、门牌号或建筑名"
              aria-label="详细地址"
              @update:value="editDetail"
              @press-enter="locateAddress"
            />
            <div class="flex flex-wrap gap-2">
              <Button
                :disabled="!ready || !fullAddress.trim()"
                @click="locateAddress"
                >定位地址</Button
              >
              <Button :disabled="!address" @click="useAddressFor('start')"
                >设为起点</Button
              >
              <Button :disabled="!address" @click="useAddressFor('end')"
                >设为终点</Button
              >
            </div>
            <p v-if="address" class="break-all text-sm text-muted-foreground">
              GCJ-02
              {{ address.point.map((value) => value.toFixed(6)).join(', ') }}
            </p>
          </div>
        </Card>

        <Card v-if="navigating && route" title="路线详情" size="small">
          <div class="space-y-3 text-sm">
            <p class="font-medium">
              {{ (route.distance / 1000).toFixed(1) }} 公里 · 约
              {{ Math.ceil(route.time / 60) }} 分钟
            </p>
            <ol
              class="max-h-48 list-decimal space-y-1 overflow-auto pl-5 text-muted-foreground"
            >
              <li v-for="(step, index) in route.steps" :key="index">
                {{ step.instruction }}
              </li>
            </ol>
          </div>
        </Card>
      </div>
    </div>
  </main>
</template>

<style scoped>
.place-card-anchor {
  position: absolute;
  z-index: 9;
  top: 0;
  left: 0;
  display: flex;
  align-items: flex-start;
  width: min(20rem, calc(100% - 1.5rem));
  pointer-events: none;
}
</style>
