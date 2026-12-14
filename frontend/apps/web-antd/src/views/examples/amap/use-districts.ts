import type { District, MapSdk } from './amap-sdk';

import { shallowRef } from 'vue';

export interface RegionOption {
  children?: RegionOption[];
  district: District;
  isLeaf: boolean;
  label: string;
  value: string;
}

function option(district: District, isLeaf = false): RegionOption {
  return { district, isLeaf, label: district.name, value: district.adcode };
}

export function useDistricts() {
  const regions = shallowRef<RegionOption[]>([]);
  const pending = new WeakMap<RegionOption, Promise<void>>();

  async function initialize(sdk: MapSdk) {
    const provinces = await sdk.districts('100000');
    regions.value = provinces.map((province) => option(province));
  }

  async function children(sdk: MapSdk, parent: RegionOption, level: number) {
    if (parent.children) return;
    const existing = pending.get(parent);
    if (existing) return existing;

    const request = (async () => {
      const districts = await sdk.districts(parent.district.adcode);
      if (level === 1) {
        parent.children = districts.map((district) => option(district, true));
      } else {
        const cities = districts.filter(
          (district) => district.level !== 'district',
        );
        const direct = districts.filter(
          (district) => district.level === 'district',
        );
        parent.children = cities.map((city) => option(city));
        if (direct.length > 0) {
          const group = option(parent.district);
          group.value = `${parent.value}-direct`;
          if (cities.length > 0) group.label = '省直辖区县';
          group.children = direct.map((district) => option(district, true));
          parent.children.push(group);
        }
      }
      parent.isLeaf = parent.children.length === 0;
      regions.value = [...regions.value];
    })();

    pending.set(parent, request);
    try {
      await request;
    } finally {
      pending.delete(parent);
    }
  }

  async function findPath(sdk: MapSdk, code: string, cityName?: string) {
    const province = regions.value.find(
      ({ value }) => value.slice(0, 2) === code.slice(0, 2),
    );
    if (!province) return [];
    await children(sdk, province, 0);
    const city =
      province.children?.find((item) =>
        item.children?.some(({ value }) => value === code),
      ) ??
      province.children?.find(
        (item) =>
          item.value === code ||
          item.value.slice(0, 4) === code.slice(0, 4) ||
          item.label === cityName,
      );
    if (!city) return [province];
    await children(sdk, city, 1);
    const district = city.children?.find(({ value }) => value === code);
    if (!district) return [province, city];
    return [province, city, district];
  }

  return { children, findPath, initialize, regions };
}
