<script lang="ts" setup>
import type { NotificationItem } from '@vben/layouts';
import type { NotificationRecord } from '#/api';

import { computed, onMounted, onUnmounted, ref, watch } from 'vue';
import { useRouter } from 'vue-router';

import { AuthenticationLoginExpiredModal } from '@vben/common-ui';

import { useWatermark } from '@vben/hooks';
import { BasicLayout, LockScreen, Notification, UserDropdown } from '@vben/layouts';
import { preferences, usePreferences } from '@vben/preferences';
import { useAccessStore, useUserStore } from '@vben/stores';

import { $t } from '#/locales';
import {
  clearNotificationsApi,
  createNotificationWebSocketTicketApi,
  deleteNotificationApi,
  getNotificationsApi,
  markAllNotificationsReadApi,
  markNotificationReadApi,
} from '#/api';
import { useAuthStore } from '#/store';
import LoginForm from '#/views/_core/authentication/login.vue';

const notifications = ref<NotificationItem[]>([]);
let notificationSocket: WebSocket | undefined;
let reconnectTimer: ReturnType<typeof setTimeout> | undefined;
let notificationLayoutMounted = false;

const router = useRouter();
const userStore = useUserStore();
const authStore = useAuthStore();
const accessStore = useAccessStore();
const { destroyWatermark, updateWatermark } = useWatermark();
const { isDark } = usePreferences();
const showDot = computed(() => notifications.value.some((item) => !item.isRead));

const menus = computed(() => [
  {
    handler: () => {
      void router.push({ name: 'Profile' }).catch((error: unknown) => {
        console.error('打开个人中心失败', error);
      });
    },
    icon: 'lucide:user',
    text: $t('page.auth.profile'),
  },
]);

const avatar = computed(() => {
  return userStore.userInfo?.avatar ?? preferences.app.defaultAvatar;
});

async function handleLogout() {
  await authStore.logout(false);
}

function toNotificationItem(item: NotificationRecord): NotificationItem {
  return {
    id: item.id,
    avatar: preferences.app.defaultAvatar,
    date: new Date(item.createdAt).toLocaleString(),
    isRead: item.isRead,
    message: item.message,
    title: item.title,
    link: item.link,
  };
}

async function loadNotifications() {
  const page = await getNotificationsApi(1, 50);
  notifications.value = page.items.map(toNotificationItem);
}

function receiveNotification(record: NotificationRecord) {
  if (!record || typeof record.id !== 'number') return;
  const item = toNotificationItem(record);
  notifications.value = [
    item,
    ...notifications.value.filter((existing) => existing.id !== item.id),
  ].slice(0, 50);
}

async function connectNotificationSocket() {
  if (!notificationLayoutMounted) return;
  try {
    const { ticket } = await createNotificationWebSocketTicketApi();
    if (!notificationLayoutMounted) return;
    const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
    const socket = new WebSocket(
      `${protocol}//${window.location.host}/ws/notifications?ticket=${encodeURIComponent(ticket)}`,
    );
    notificationSocket = socket;
    socket.addEventListener('message', (event) => {
      try {
        const payload = JSON.parse(String(event.data)) as {
          data?: NotificationRecord;
          type?: string;
        };
        if (payload.type === 'notification' && payload.data) {
          receiveNotification(payload.data);
        }
      } catch (error) {
        console.error('读取实时通知失败', error);
      }
    });
    socket.addEventListener('close', () => {
      if (!notificationLayoutMounted) return;
      reconnectTimer = setTimeout(() => void connectNotificationSocket(), 3000);
    });
  } catch {
    // API 暂不可用时仍可使用页面；下次登录/刷新时会重新建立连接。
  }
}

function handleNoticeClear() {
  void clearNotificationsApi()
    .then(() => {
      notifications.value = [];
    })
    .catch((error: unknown) => console.error('清空通知失败', error));
}

function markRead(id: number | string) {
  void markNotificationReadApi(id)
    .then(() => {
      const item = notifications.value.find((notification) => notification.id === id);
      if (item) item.isRead = true;
    })
    .catch((error: unknown) => console.error('标记通知已读失败', error));
}

function remove(id: number | string) {
  void deleteNotificationApi(id)
    .then(() => {
      notifications.value = notifications.value.filter((item) => item.id !== id);
    })
    .catch((error: unknown) => console.error('删除通知失败', error));
}

function handleMakeAll() {
  void markAllNotificationsReadApi()
    .then(() => {
      notifications.value.forEach((item) => (item.isRead = true));
    })
    .catch((error: unknown) => console.error('全部标记已读失败', error));
}

const viewAll = () => {};

const handleClick = (item: NotificationItem) => {
  if (item.link) navigateTo(item.link, item.query, item.state);
};

function navigateTo(link: string, query?: Record<string, any>, state?: Record<string, any>) {
  if (link.startsWith('http://') || link.startsWith('https://')) {
    window.open(link, '_blank', 'noopener,noreferrer');
  } else {
    void router.push({ path: link, query: query || {}, state }).catch((error: unknown) => {
      console.error('打开通知链接失败', error);
    });
  }
}

onMounted(() => {
  notificationLayoutMounted = true;
  void loadNotifications().catch(() => {});
  void connectNotificationSocket();
});

onUnmounted(() => {
  notificationLayoutMounted = false;
  if (reconnectTimer) clearTimeout(reconnectTimer);
  notificationSocket?.close();
});

watch(
  () => ({
    enable: preferences.app.watermark,
    content: preferences.app.watermarkContent,
    isDark: isDark.value,
  }),
  async ({ enable, content, isDark: isDarkValue }) => {
    if (enable) {
      const watermarkColor = isDarkValue ? 'rgba(255, 255, 255, 0.12)' : 'rgba(0, 0, 0, 0.12)';

      await updateWatermark({
        advancedStyle: {
          colorStops: [
            {
              color: watermarkColor,
              offset: 0,
            },
            {
              color: watermarkColor,
              offset: 1,
            },
          ],
          type: 'linear',
        },
        content: content || `${userStore.userInfo?.username} - ${userStore.userInfo?.realName}`,
      });
    } else {
      destroyWatermark();
    }
  },
  {
    immediate: true,
  },
);
</script>

<template>
  <BasicLayout
    :avatar
    :text="userStore.userInfo?.realName"
    @clear-preferences-and-logout="handleLogout"
    @logout="handleLogout"
  >
    <template #user-dropdown>
      <UserDropdown
        :avatar
        :menus
        :text="userStore.userInfo?.realName"
        description="ann.vben@gmail.com"
        tag-text="Pro"
        @clear-preferences-and-logout="handleLogout"
        @logout="handleLogout"
      />
    </template>
    <template #notification>
      <Notification
        :dot="showDot"
        :notifications="notifications"
        @clear="handleNoticeClear"
        @read="(item) => item.id && markRead(item.id)"
        @remove="(item) => item.id && remove(item.id)"
        @make-all="handleMakeAll"
        @on-click="handleClick"
        @view-all="viewAll"
      />
    </template>
    <template #extra>
      <AuthenticationLoginExpiredModal v-model:open="accessStore.loginExpired" :avatar>
        <LoginForm />
      </AuthenticationLoginExpiredModal>
    </template>
    <template #lock-screen>
      <LockScreen :avatar @to-login="handleLogout" />
    </template>
  </BasicLayout>
</template>
