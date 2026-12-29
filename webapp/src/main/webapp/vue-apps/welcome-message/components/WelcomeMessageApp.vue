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
<template>
  <v-app :class="appClass">
    <!-- The drawer stays outside the condition: saving everything off hides the block while the drawer is still open -->
    <v-card
      v-if="canView"
      class="hover-reveal-parent d-flex flex-column align-center justify-center border-box-sizing position-relative application-body pa-5"
      min-width="100%"
      max-width="100%"
      flat>
      <!-- d-flex would win over the display class on a same element -->
      <div
        v-for="device in devices"
        :key="device.key"
        :class="[device.displayClass, getButtonsSpacing(device)]"
        class="full-width border-box-sizing">
        <v-fade-transition :appear="!reducedMotion">
          <welcome-message-content
            :settings="settings[device.key]"
            :user="$root.user"
            :mobile="device.key === 'mobile'"
            heading />
        </v-fade-transition>
      </div>
      <div
        v-if="$root.canEdit || canHide"
        :class="$vuetify.rtl ? 'l-0' : 'r-0'"
        class="position-absolute z-index-two t-0 ma-1">
        <v-btn
          v-if="$root.canEdit"
          :title="$t('welcomeMessage.settings.edit')"
          :aria-label="$t('welcomeMessage.settings.edit')"
          class="welcome-message-settings-button hover-reveal"
          small
          icon
          @click="openSettings">
          <v-icon size="18">fa-cog</v-icon>
        </v-btn>
        <hide-application-button
          v-if="canHide"
          :name="$root.name"
          :label="$t('welcomeMessage.hide')"
          :error-label="$t('welcomeMessage.hideError')"
          type="welcomeMessage"
          @hidden="$root.hidden = true" />
      </div>
    </v-card>
    <welcome-message-settings-drawer
      v-if="settingsDrawer"
      ref="settingsDrawer" />
  </v-app>
</template>
<script>
import {isInLayoutEditor} from '../../common/js/LayoutEditor.js';
import {hasAvatar, hasLines} from '../welcomeMessage.js';

// The classes of the display options of the page layout editor, which its mobile view applies too
const DEVICES = [
  {key: 'desktop', displayClass: 'hidden-sm-and-down'},
  {key: 'mobile', displayClass: 'hidden-md-and-up'},
];

export default {
  data: () => ({
    settingsDrawer: false,
    inLayoutEditor: false,
    // The fade of the greeting is a motion the user may have turned off
    reducedMotion: window.matchMedia('(prefers-reduced-motion: reduce)').matches,
  }),
  computed: {
    settings() {
      return this.$root.settings;
    },
    filledDevices() {
      return DEVICES.filter(({key}) => hasAvatar(this.settings[key], this.$root.user)
        || hasLines(this.$root.getLines(this.settings[key])));
    },
    // The page layout editor shows every device, with a hint for an empty one
    devices() {
      return this.inLayoutEditor ? DEVICES : this.filledDevices;
    },
    appClass() {
      return this.devices.length === 1 && this.devices[0].displayClass;
    },
    canHide() {
      return this.$root.allowHiding && !!eXo.env.portal.userName;
    },
    canView() {
      return this.inLayoutEditor || (this.filledDevices.length > 0 && !this.$root.hidden);
    },
  },
  watch: {
    canView() {
      this.$root.$updateApplicationVisibility(this.canView);
    },
  },
  mounted() {
    this.inLayoutEditor = isInLayoutEditor(this);
    this.$root.$updateApplicationVisibility(this.canView);
  },
  methods: {
    // Keeps a message aligned to their side clear of the buttons shown over the card
    getButtonsSpacing({key}) {
      const count = [this.$root.canEdit, this.canHide].filter(Boolean).length;
      const buttonsSide = this.$vuetify.rtl ? 'left' : 'right';
      return count && this.settings[key].alignment === buttonsSide && (count > 1 ? 'pe-11' : 'pe-4');
    },
    async openSettings() {
      this.settingsDrawer = true;
      await this.$nextTick();
      this.$refs.settingsDrawer.open();
    },
  },
};
</script>
