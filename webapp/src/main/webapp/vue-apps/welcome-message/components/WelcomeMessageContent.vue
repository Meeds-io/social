<!--

 This file is part of the Meeds project (https://meeds.io/).

 Copyright (C) 2026 Meeds Association contact@meeds.io

 This program is free software; you can redistribute it and/or
 modify it under the terms of the GNU Lesser General Public
 License as published by the Free Software Foundation; either
 version 3 of the License, or (at your option) any later version.
 This program is distributed in the hope that it will be useful,
 but WITHOUT ANY WARRANTY; without even the implied warranty of
 MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 Lesser General Public License for more details.

 You should have received a copy of the GNU Lesser General Public License
 along with this program; if not, write to the Free Software Foundation,
 Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.

-->

<!-- The greeting of one device: the avatar with the line above or beside it -->
<template>
  <component
    :is="heading ? 'h1' : 'div'"
    v-if="avatar || greeting"
    :class="above ? 'flex-column' : 'flex-row'"
    class="welcome-message-greeting d-flex align-center justify-center ma-0">
    <v-avatar
      v-if="avatar"
      :size="settings.avatarSize"
      :class="greeting && (above ? 'mb-3' : 'me-4')"
      class="welcome-message-avatar flex-shrink-0">
      <img :src="user.avatarUrl" :alt="greeting ? '' : user.fullName">
    </v-avatar>
    <span
      v-if="greeting"
      :class="above ? 'text-center' : 'text-start'"
      class="text-title text-break">{{ greeting }}</span>
  </component>
  <div v-else class="text-subtitle text-center">
    {{ $t('welcomeMessage.nothingToShow') }}
  </div>
</template>
<script>
import {hasAvatar} from '../welcomeMessage.js';

export default {
  props: {
    // Settings of the device
    settings: {
      type: Object,
      default: null,
    },
    user: {
      type: Object,
      default: null,
    },
    // The settings preview is no title of the page
    heading: {
      type: Boolean,
      default: false,
    },
  },
  computed: {
    above() {
      return this.settings.avatarPosition === 'above';
    },
    avatar() {
      return hasAvatar(this.settings, this.user);
    },
    greeting() {
      return this.$root.getGreeting(this.settings);
    },
  },
};
</script>
