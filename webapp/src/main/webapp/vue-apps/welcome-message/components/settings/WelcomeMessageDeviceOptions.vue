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

<!-- The settings of the message on one device -->
<template>
  <div>
    <div class="d-flex align-center mb-2">
      <v-icon size="16" class="icon-default-color me-2">{{ icon }}</v-icon>
      <div class="flex-grow-1 text-body font-weight-bold text-start">{{ label }}</div>
      <v-btn
        :aria-pressed="previewed ? 'true' : 'false'"
        :aria-label="$t('welcomeMessage.settings.previewDevice', {0: label})"
        :outlined="!previewed"
        class="text-none"
        color="primary"
        elevation="0"
        small
        @click="$emit('preview')">
        {{ $t('welcomeMessage.settings.preview') }}
      </v-btn>
    </div>
    <setting-option
      :label="$t('welcomeMessage.settings.showAvatar')"
      :value="settings.showAvatar"
      class="welcome-message-show-avatar"
      @input="update('showAvatar', $event)" />
    <template v-if="settings.showAvatar">
      <setting-option
        :label="$t('welcomeMessage.settings.avatarSize')"
        :hint="$t('welcomeMessage.settings.avatarSize.hint')">
        <number-input
          :value="settings.avatarSize"
          :min="32"
          :max="160"
          :step="8"
          :minus-title="$t('welcomeMessage.settings.avatarSize.decrease')"
          :plus-title="$t('welcomeMessage.settings.avatarSize.increase')"
          class="my-n2"
          @input="update('avatarSize', $event)" />
      </setting-option>
      <setting-radios
        :label="$t('welcomeMessage.settings.avatarPosition')"
        :value="settings.avatarPosition"
        :options="positions"
        class="welcome-message-avatar-position"
        @input="update('avatarPosition', $event)" />
    </template>
    <setting-option
      :label="$t('welcomeMessage.settings.showText')"
      :value="settings.showText"
      class="welcome-message-show-text"
      @input="update('showText', $event)" />
    <template v-if="settings.showText">
      <setting-option :label="$t('welcomeMessage.settings.text')">
        <select
          :id="`${fieldId}Text`"
          :value="settings.text"
          :aria-label="$t('welcomeMessage.settings.text')"
          class="width-auto ignore-vuetify-classes my-0"
          @change="update('text', $event.target.value)">
          <option
            v-for="text in texts"
            :key="text"
            :value="text">
            {{ $t(`welcomeMessage.text.${text}`) }}
          </option>
        </select>
      </setting-option>
      <translation-text-field
        v-if="settings.text === 'custom'"
        :id="`${fieldId}CustomText`"
        :value="settings.customText"
        :default-language="$root.defaultLanguage"
        :placeholder="$t('welcomeMessage.settings.customText.placeholder')"
        :maxlength="255"
        class="mb-4"
        drawer-title="welcomeMessage.settings.customText.translation"
        no-expand-icon
        back-icon
        @input="update('customText', $event)" />
    </template>
    <setting-option
      :label="$t('welcomeMessage.settings.showFirstName')"
      :hint="$t('welcomeMessage.settings.showFirstName.hint')"
      :value="settings.showFirstName"
      class="welcome-message-show-first-name"
      @input="update('showFirstName', $event)" />
    <setting-option
      :label="$t('welcomeMessage.settings.showDate')"
      :hint="$t('welcomeMessage.settings.showDate.hint')"
      :value="settings.showDate"
      class="welcome-message-show-date"
      @input="update('showDate', $event)" />
    <setting-option
      :label="$t('welcomeMessage.settings.showSubtitle')"
      :hint="$t('welcomeMessage.settings.showSubtitle.hint')"
      :value="settings.showSubtitle"
      class="welcome-message-show-subtitle"
      @input="update('showSubtitle', $event)" />
    <template v-if="settings.showSubtitle">
      <label :for="`${fieldId}Subtitle`" class="d-block text-body text-start mb-2">
        {{ $t('welcomeMessage.settings.subtitle') }}
      </label>
      <!-- Left empty, the subtitle is the one shown as placeholder, in the language of each user -->
      <translation-text-field
        :id="`${fieldId}Subtitle`"
        :value="settings.subtitle"
        :default-language="$root.defaultLanguage"
        :placeholder="$t('welcomeMessage.subtitle.default')"
        :maxlength="255"
        class="mb-4"
        drawer-title="welcomeMessage.settings.subtitle.translation"
        no-expand-icon
        back-icon
        @input="update('subtitle', $event)" />
    </template>
    <setting-radios
      :label="$t('welcomeMessage.settings.alignment')"
      :value="settings.alignment"
      :options="alignments"
      class="welcome-message-alignment"
      @input="update('alignment', $event)" />
  </div>
</template>
<script>
export default {
  props: {
    settings: {
      type: Object,
      default: null,
    },
    label: {
      type: String,
      default: null,
    },
    icon: {
      type: String,
      default: null,
    },
    // Prefix of the ids of the fields
    fieldId: {
      type: String,
      default: null,
    },
    // Whether the preview shows this device
    previewed: {
      type: Boolean,
      default: false,
    },
  },
  data: () => ({
    texts: ['hello', 'hi', 'welcome', 'custom'],
  }),
  computed: {
    positions() {
      return this.getOptions('avatarPosition', ['above', 'before']);
    },
    alignments() {
      return this.getOptions('alignment', ['left', 'center', 'right']);
    },
  },
  methods: {
    getOptions(setting, values) {
      return values.map(value => ({
        value,
        label: this.$t(`welcomeMessage.settings.${setting}.${value}`),
      }));
    },
    update(key, value) {
      this.$emit('update', key, value);
    },
  },
};
</script>
