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
  <exo-drawer
    ref="drawer"
    id="welcomeMessageSettingsDrawer"
    :loading="saving"
    :right="!$vuetify.rtl">
    <template #title>
      {{ $t('welcomeMessage.settings.title') }}
    </template>
    <template v-if="settings" #content>
      <div class="pa-4">
        <v-card
          class="d-flex align-center justify-center tinted-surface-background-color pa-4 mb-4"
          min-height="72"
          flat>
          <welcome-message-content
            :settings="settings[previewedDevice]"
            :user="$root.user"
            :mobile="previewedDevice === 'mobile'" />
        </v-card>
        <div class="text-body font-weight-bold text-start mb-2">{{ $t('welcomeMessage.settings.display') }}</div>
        <setting-option
          v-model="settings.allowHiding"
          :label="$t('welcomeMessage.settings.allowHiding')" />
        <welcome-message-device-options
          v-for="device in devices"
          :key="`${device.key}-${version}`"
          :settings="settings[device.key]"
          :label="device.label"
          :icon="device.icon"
          :field-id="`welcomeMessage${_uid}-${device.key}`"
          :previewed="previewedDevice === device.key"
          :mobile="device.key === 'mobile'"
          :class="`welcome-message-${device.key}-options`"
          @preview="previewedDevice = device.key"
          @update="(key, value) => update(device.key, key, value)" />
      </div>
    </template>
    <template #footer>
      <div class="d-flex justify-end">
        <v-btn
          :disabled="saving"
          class="btn me-2"
          @click="close">
          {{ $t('welcomeMessage.settings.cancel') }}
        </v-btn>
        <v-btn
          :disabled="!valid"
          :loading="saving"
          class="btn btn-primary"
          @click="save">
          {{ $t('welcomeMessage.settings.save') }}
        </v-btn>
      </div>
    </template>
  </exo-drawer>
</template>
<script>
import {getSettings, isSameSettings, saveSettings} from '../../../common/js/PortletSettingsService.js';

export default {
  data: () => ({
    settings: null,
    previewedDevice: 'desktop',
    saving: false,
    // number-input reads its value only when created: renewed at each opening
    version: 0,
  }),
  computed: {
    devices() {
      return [
        {key: 'desktop', label: this.$t('welcomeMessage.settings.desktop'), icon: 'fa-desktop'},
        {key: 'mobile', label: this.$t('welcomeMessage.settings.mobile'), icon: 'fa-mobile-alt'},
      ];
    },
    // The text in the default language is the one shown when a translation is missing
    valid() {
      return !!this.settings && this.devices.every(({key}) => {
        const {showText, text, customText} = this.settings[key];
        return !showText || text !== 'custom' || !!customText?.[this.$root.defaultLanguage]?.trim();
      });
    },
  },
  methods: {
    open() {
      this.settings = structuredClone(this.$root.settings);
      this.previewedDevice = this.$itemLook.isMobileWidth(this.$vuetify.breakpoint.width) ? 'mobile' : 'desktop';
      this.version++;
      this.$refs.drawer.open();
    },
    close() {
      this.$refs.drawer.close();
    },
    update(device, key, value) {
      // The number and translation fields emit their value when created, which is no change to preview
      if (isSameSettings({value}, {value: this.settings[device][key]})) {
        return;
      }
      // The translation field keeps changing the object it emits
      this.settings[device] = {...this.settings[device], [key]: structuredClone(value)};
      this.previewedDevice = device;
    },
    save() {
      const settings = structuredClone(this.settings);
      this.saving = true;
      return saveSettings(this.$root.saveSettingsUrl, settings)
        .then(() => getSettings(this.$root.settingsUrl))
        .then(({name, settings: stored}) => {
          this.$root.settings = stored;
          // Turning hiding off shows the block again to everyone who hid it
          this.$root.allowHiding = stored.allowHiding;
          this.$root.hidden = this.$root.hidden && stored.allowHiding;
          // The users' choices to hide the message are kept by name
          if (name !== this.$root.name) {
            this.$root.name = name;
            this.$root.hidden = false;
          }
          if (!isSameSettings(settings, stored)) {
            throw new Error('The settings of the welcome message were refused');
          }
          this.$root.$emit('alert-message', this.$t('welcomeMessage.settings.saved'), 'success');
          this.close();
        })
        .catch(() => this.$root.$emit('alert-message', this.$t('welcomeMessage.settings.saveError'), 'error'))
        .finally(() => this.saving = false);
    },
  },
};
</script>
