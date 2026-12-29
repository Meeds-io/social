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

<!-- The message of one device: the avatar above or beside the date, the greeting and the subtitle -->
<template>
  <div
    v-if="avatar || hasLines"
    :class="blockClass"
    class="d-flex full-width">
    <v-avatar
      v-if="avatar"
      :size="settings.avatarSize"
      :class="hasLines && avatarSpacing"
      class="border-base-background elevation-4 flex-shrink-0">
      <img
        :src="user.avatarUrl"
        :alt="lines.greeting ? '' : user.fullName"
        class="object-fit-cover">
    </v-avatar>
    <div
      v-if="hasLines"
      :class="linesClass"
      class="min-width-0 text-break">
      <div
        v-if="lines.date"
        :class="dateSpacing"
        class="welcome-message-date text-subtitle line-height-normal font-weight-bold">
        {{ lines.date }}
      </div>
      <component
        :is="heading ? 'h1' : 'div'"
        v-if="lines.greeting"
        :class="lines.subtitle && (mobile ? 'mb-1' : 'mb-2')"
        class="welcome-message-text text-title line-height-normal mt-0 mx-0">
        {{ lines.greeting }}
      </component>
      <div
        v-if="lines.subtitle"
        class="welcome-message-subtitle text-subtitle line-height-normal">
        {{ lines.subtitle }}
      </div>
    </div>
  </div>
  <div v-else class="text-subtitle text-center full-width">
    {{ $t('welcomeMessage.nothingToShow') }}
  </div>
</template>
<script>
import {hasAvatar, hasLines} from '../welcomeMessage.js';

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
    // A phone's message is tighter
    mobile: {
      type: Boolean,
      default: false,
    },
  },
  computed: {
    above() {
      return this.settings.avatarPosition === 'above';
    },
    avatarSpacing() {
      const spacing = this.mobile ? 3 : 4;
      return this.above ? `mb-${spacing}` : `me-${spacing}`;
    },
    dateSpacing() {
      if (this.mobile) {
        return (this.lines.greeting || this.lines.subtitle) && 'mb-1';
      }
      return this.lines.greeting ? 'mb-4' : this.lines.subtitle && 'mb-2';
    },
    avatar() {
      return hasAvatar(this.settings, this.user);
    },
    lines() {
      return this.$root.getLines(this.settings);
    },
    hasLines() {
      return hasLines(this.lines);
    },
    // The flex classes follow the reading direction, the setting names a side of the screen
    flexAlignment() {
      const {alignment} = this.settings;
      if (alignment === 'center') {
        return alignment;
      }
      return (alignment === 'left') === !this.$vuetify.rtl ? 'start' : 'end';
    },
    blockClass() {
      return this.above ? `flex-column align-${this.flexAlignment}` : `align-center justify-${this.flexAlignment}`;
    },
    // Beside the avatar, centered lines start at its side
    linesClass() {
      const {alignment} = this.settings;
      return !this.above && alignment === 'center' ? 'text-start' : `text-${alignment}`;
    },
  },
};
</script>
