<!--

 This file is part of the Meeds project (https://meeds.io/).

 Copyright (C) 2020 - 2024 Meeds Association contact@meeds.io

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
  <div>
    <div
      v-if="!noToggle"
      class="d-flex align-center">
      <div
        :class="textBold && 'font-weight-bold' || 'text-header'"
        class="me-auto">
        {{ $t('layout.textStyle') }}
      </div>
      <v-switch
        v-model="enabled"
        class="ms-auto my-auto me-n2" />
    </div>
    <v-list-item
      v-if="rowsShown && customTitle"
      :class="contrastBackground && 'flex-wrap'"
      class="textColorRow textColorRow-title pa-0"
      dense>
      <v-list-item-content
        :style="contrastBackground && 'flex: 1 0 auto'"
        class="my-auto text-body font-weight-bold">
        {{ $t('layout.textColorTitle') }}
        <styling-contrast-ratio
          v-if="contrastBackground"
          :color="shownColors.title || textPlaceholders.title"
          :background="contrastBackground" />
      </v-list-item-content>
      <v-list-item-action
        class="me-0 my-auto ms-auto">
        <v-btn-toggle v-model="textTitleStyle" multiple>
          <v-btn value="bold" small>
            <v-icon size="18">fa-bold</v-icon>
          </v-btn>
          <v-btn value="italic" small>
            <v-icon size="18">fa-italic</v-icon>
          </v-btn>
        </v-btn-toggle>
      </v-list-item-action>
      <v-list-item-action
        class="me-0 my-auto">
        <number-input
          v-if="textTitleFontSize"
          v-model="textTitleFontSize"
          :min="1"
          :max="60"
          :step="1" />
      </v-list-item-action>
      <v-list-item-action
        :class="contrastBackground && 'ms-auto' || 'ms-0'"
        class="my-auto">
        <styling-color-picker
          :value="shownColors.title"
          :placeholder="textPlaceholders.title"
          :restore-label="restoreLabels && restoreLabels.title"
          min-text-width="78"
          class="my-auto"
          @input="textTitleColor = $event"
          @restore="$emit('restore', 'title')" />
      </v-list-item-action>
      <styling-contrast-ratio
        v-if="contrastBackground"
        :color="shownColors.title || textPlaceholders.title"
        :background="contrastBackground"
        :warning="contrastWarning"
        warning-only />
    </v-list-item>
    <styling-text-background-input
      v-if="rowsShown && customTitle && textBackground"
      v-model="container"
      type-prefix="Title"
      class="mb-4">
      <template v-if="$slots['title-background-image']" #image>
        <slot name="title-background-image"></slot>
      </template>
    </styling-text-background-input>
    <v-list-item
      v-if="rowsShown && customHeader"
      :class="contrastBackground && 'flex-wrap'"
      class="textColorRow textColorRow-header pa-0"
      dense>
      <v-list-item-content
        :style="contrastBackground && 'flex: 1 0 auto'"
        class="my-auto text-body font-weight-bold">
        {{ $t('layout.textColorHeader') }}
        <styling-contrast-ratio
          v-if="contrastBackground"
          :color="shownColors.header || textPlaceholders.header"
          :background="contrastBackground" />
      </v-list-item-content>
      <v-list-item-action
        class="me-0 my-auto ms-auto">
        <v-btn-toggle v-model="textHeaderStyle" multiple>
          <v-btn value="bold" small>
            <v-icon size="18">fa-bold</v-icon>
          </v-btn>
          <v-btn value="italic" small>
            <v-icon size="18">fa-italic</v-icon>
          </v-btn>
        </v-btn-toggle>
      </v-list-item-action>
      <v-list-item-action
        class="me-0 my-auto">
        <number-input
          v-if="textHeaderFontSize"
          v-model="textHeaderFontSize"
          :min="1"
          :max="60"
          :step="1" />
      </v-list-item-action>
      <v-list-item-action
        :class="contrastBackground && 'ms-auto' || 'ms-0'"
        class="my-auto">
        <styling-color-picker
          :value="shownColors.header"
          :placeholder="textPlaceholders.header"
          :restore-label="restoreLabels && restoreLabels.header"
          min-text-width="78"
          class="my-auto"
          @input="textHeaderColor = $event"
          @restore="$emit('restore', 'header')" />
      </v-list-item-action>
      <styling-contrast-ratio
        v-if="contrastBackground"
        :color="shownColors.header || textPlaceholders.header"
        :background="contrastBackground"
        :warning="contrastWarning"
        warning-only />
    </v-list-item>
    <styling-text-background-input
      v-if="rowsShown && customHeader && textBackground"
      v-model="container"
      type-prefix="Header"
      class="mb-4">
      <template v-if="$slots['header-background-image']" #image>
        <slot name="header-background-image"></slot>
      </template>
    </styling-text-background-input>
    <v-list-item
      v-if="rowsShown && customText"
      :class="contrastBackground && 'flex-wrap'"
      class="textColorRow textColorRow-body pa-0"
      dense>
      <v-list-item-content
        :style="contrastBackground && 'flex: 1 0 auto'"
        class="my-auto text-body font-weight-bold">
        {{ $t('layout.textColorBody') }}
        <styling-contrast-ratio
          v-if="contrastBackground"
          :color="shownColors.text || textPlaceholders.text"
          :background="contrastBackground" />
      </v-list-item-content>
      <v-list-item-action
        class="me-0 my-auto ms-auto">
        <v-btn-toggle v-model="textStyle" multiple>
          <v-btn value="bold" small>
            <v-icon size="18">fa-bold</v-icon>
          </v-btn>
          <v-btn value="italic" small>
            <v-icon size="18">fa-italic</v-icon>
          </v-btn>
        </v-btn-toggle>
      </v-list-item-action>
      <v-list-item-action
        class="me-0 my-auto">
        <number-input
          v-if="textFontSize"
          v-model="textFontSize"
          :min="1"
          :max="60"
          :step="1" />
      </v-list-item-action>
      <v-list-item-action
        :class="contrastBackground && 'ms-auto' || 'ms-0'"
        class="my-auto">
        <styling-color-picker
          :value="shownColors.text"
          :placeholder="textPlaceholders.text"
          :restore-label="restoreLabels && restoreLabels.text"
          min-text-width="78"
          class="my-auto"
          @input="textColor = $event"
          @restore="$emit('restore', 'text')" />
      </v-list-item-action>
      <styling-contrast-ratio
        v-if="contrastBackground"
        :color="shownColors.text || textPlaceholders.text"
        :background="contrastBackground"
        :warning="contrastWarning"
        warning-only />
    </v-list-item>
    <v-list-item
      v-if="rowsShown && customSubTitle"
      :class="contrastBackground && 'flex-wrap'"
      class="textColorRow textColorRow-subtitle pa-0"
      dense>
      <v-list-item-content
        :style="contrastBackground && 'flex: 1 0 auto'"
        class="my-auto text-body font-weight-bold">
        {{ $t('layout.textColorSubtitle') }}
        <styling-contrast-ratio
          v-if="contrastBackground"
          :color="shownColors.subtitle || textPlaceholders.subtitle"
          :background="contrastBackground" />
      </v-list-item-content>
      <v-list-item-action
        class="me-0 my-auto ms-auto">
        <v-btn-toggle v-model="textSubtitleStyle" multiple>
          <v-btn value="bold" small>
            <v-icon size="18">fa-bold</v-icon>
          </v-btn>
          <v-btn value="italic" small>
            <v-icon size="18">fa-italic</v-icon>
          </v-btn>
        </v-btn-toggle>
      </v-list-item-action>
      <v-list-item-action
        class="me-0 my-auto">
        <number-input
          v-if="textSubtitleFontSize"
          v-model="textSubtitleFontSize"
          :min="1"
          :max="60"
          :step="1" />
      </v-list-item-action>
      <v-list-item-action
        :class="contrastBackground && 'ms-auto' || 'ms-0'"
        class="my-auto">
        <styling-color-picker
          :value="shownColors.subtitle"
          :placeholder="textPlaceholders.subtitle"
          :restore-label="restoreLabels && restoreLabels.subtitle"
          min-text-width="78"
          class="my-auto"
          @input="textSubtitleColor = $event"
          @restore="$emit('restore', 'subtitle')" />
      </v-list-item-action>
      <styling-contrast-ratio
        v-if="contrastBackground"
        :color="shownColors.subtitle || textPlaceholders.subtitle"
        :background="contrastBackground"
        :warning="contrastWarning"
        warning-only />
    </v-list-item>
    <v-list-item
      v-if="rowsShown && customIcon"
      :class="contrastBackground && 'flex-wrap'"
      class="textColorRow textColorRow-icon pa-0"
      dense>
      <v-list-item-content
        :style="contrastBackground && 'flex: 1 0 auto'"
        class="my-auto text-body font-weight-bold">
        {{ $t('layout.textColorIcon') }}
        <styling-contrast-ratio
          v-if="contrastBackground"
          :color="shownColors.icon || effectiveIconPlaceholder"
          :background="contrastBackground" />
      </v-list-item-content>
      <v-list-item-action
        :class="contrastBackground && 'ms-auto' || 'ms-0'"
        class="my-auto">
        <styling-color-picker
          :value="shownColors.icon"
          :placeholder="effectiveIconPlaceholder"
          :restore-label="restoreLabels && restoreLabels.icon"
          min-text-width="78"
          class="my-auto"
          @input="iconColor = $event"
          @restore="$emit('restore', 'icon')" />
      </v-list-item-action>
      <styling-contrast-ratio
        v-if="contrastBackground"
        :color="shownColors.icon || effectiveIconPlaceholder"
        :background="contrastBackground"
        :warning="contrastWarning"
        warning-only />
    </v-list-item>
  </div>
</template>
<script>
export default {
  props: {
    value: {
      type: Object,
      default: null,
    },
    pageStyle: {
      type: Boolean,
      default: false,
    },
    textBold: {
      type: Boolean,
      default: false,
    },
    // Sections offered (Branding and Theme hides the ones an area does not have)
    customTitle: {
      type: Boolean,
      default: true,
    },
    customHeader: {
      type: Boolean,
      default: true,
    },
    customText: {
      type: Boolean,
      default: true,
    },
    customSubTitle: {
      type: Boolean,
      default: true,
    },
    // Icon colour row, offered where the styled level carries an icon colour of its own
    customIcon: {
      type: Boolean,
      default: false,
    },
    // Colour the Icon row inherits while nothing is stored at this level (the platform's for a page, the page's for an
    // application); the built-in grey when the caller knows none
    iconPlaceholder: {
      type: String,
      default: null,
    },
    // Colours the Title, Header, Text and Subtitle rows show while nothing is set at this level, keyed title, header,
    // text and subtitle; a row the caller gives none shows an empty picker
    colorPlaceholders: {
      type: Object,
      default: null,
    },
    // Title and Header text backgrounds (the only two that exist); off for areas that have none (Branding Topbar, Sidebars, Drawers)
    textBackground: {
      type: Boolean,
      default: true,
    },
    // Hides the "Text" header and its enable switch and always shows the rows, where the area always carries text values
    noToggle: {
      type: Boolean,
      default: false,
    },
    // The background the rows' colors are read on: each row then shows its contrast ratio, recalculated as its color
    // changes
    contrastBackground: {
      type: String,
      default: null,
    },
    // Shown under a contrast ratio below 4.5:1
    contrastWarning: {
      type: String,
      default: null,
    },
    // Colors of the rows left on Auto on the background shown, keyed title, header, text, subtitle and icon: a row
    // given one shows it, and stores nothing until a color is picked
    autoColors: {
      type: Object,
      default: null,
    },
    // Labels of an inline restore action, keyed title, header, text, subtitle and icon: a row given one shows it, and
    // its click emits restore with the row's key
    restoreLabels: {
      type: Object,
      default: null,
    },
  },
  data: () => ({
    // Shapes the colour picker parses as written: #RGB(A), #RRGGBB(AA) and transparent; anything else it re-emits as garbage
    pickerColorPattern: /^(#([0-9a-f]{3,4}|[0-9a-f]{6}|[0-9a-f]{8})|transparent)$/i,
    defaultIconColor: '#707070',
    container: null,
    enabled: false,
    textTitleColor: null,
    textTitleFontSize: 0,
    textTitleStyle: ['bold'],
    textHeaderColor: null,
    textHeaderFontSize: 0,
    textHeaderStyle: [],
    textColor: null,
    textFontSize: 0,
    textStyle: [],
    textSubtitleColor: null,
    textSubtitleFontSize: 0,
    textSubtitleStyle: [],
    iconColor: null,
    initialized: false,
  }),
  computed: {
    // The rows show while the switch is on, and always where there is none
    rowsShown() {
      return this.noToggle || this.enabled;
    },
    // The inherited colour handed to the picker: the caller's when the picker can parse it, else the built-in grey
    effectiveIconPlaceholder() {
      return this.pickerColor(this.iconPlaceholder) || this.pickerColor(this.defaultIconColor) || '#707070';
    },
    // The colour each row shows: its Auto colour when the caller gives one, else its own
    shownColors() {
      return {
        title: this.autoColors?.title || this.textTitleColor,
        header: this.autoColors?.header || this.textHeaderColor,
        text: this.autoColors?.text || this.textColor,
        subtitle: this.autoColors?.subtitle || this.textSubtitleColor,
        icon: this.autoColors?.icon || this.iconColor,
      };
    },
    // The caller's colours for the text rows, each kept only when the picker can parse it
    textPlaceholders() {
      return {
        title: this.pickerColor(this.colorPlaceholders?.title),
        header: this.pickerColor(this.colorPlaceholders?.header),
        text: this.pickerColor(this.colorPlaceholders?.text),
        subtitle: this.pickerColor(this.colorPlaceholders?.subtitle),
      };
    },
  },
  watch: {
    container: {
      deep: true,
      handler() {
        if (this.container) {
          this.$emit('input', this.container);
        }
      },
    },
    textTitleColor() {
      if (this.initialized) {
        this.$set(this.container, 'textTitleColor', this.textTitleColor);
        this.$emit('refresh');
      }
    },
    textTitleFontSize() {
      if (this.initialized) {
        this.$set(this.container, 'textTitleFontSize', this.textTitleFontSize && `${this.textTitleFontSize}px`);
        this.$emit('refresh');
      }
    },
    textTitleStyle: {
      deep: true,
      handler(value, previous) {
        if (this.initialized) {
          this.applyStyleToggles(value, previous, 'textTitleFontWeight', 'textTitleFontStyle');
          this.$emit('refresh');
        }
      },
    },
    textHeaderColor() {
      if (this.initialized) {
        this.$set(this.container, 'textHeaderColor', this.textHeaderColor);
        this.$emit('refresh');
      }
    },
    textHeaderFontSize() {
      if (this.initialized) {
        this.$set(this.container, 'textHeaderFontSize', this.textHeaderFontSize && `${this.textHeaderFontSize}px`);
        this.$emit('refresh');
      }
    },
    textHeaderStyle: {
      deep: true,
      handler(value, previous) {
        if (this.initialized) {
          this.applyStyleToggles(value, previous, 'textHeaderFontWeight', 'textHeaderFontStyle');
          this.$emit('refresh');
        }
      }
    },
    textColor() {
      if (this.initialized) {
        this.$set(this.container, 'textColor', this.textColor);
        this.$emit('refresh');
      }
    },
    textFontSize() {
      if (this.initialized) {
        this.$set(this.container, 'textFontSize', this.textFontSize && `${this.textFontSize}px`);
        this.$emit('refresh');
      }
    },
    textStyle: {
      deep: true,
      handler(value, previous) {
        if (this.initialized) {
          this.applyStyleToggles(value, previous, 'textFontWeight', 'textFontStyle');
          this.$emit('refresh');
        }
      }
    },
    textSubtitleColor() {
      if (this.initialized) {
        this.$set(this.container, 'textSubtitleColor', this.textSubtitleColor);
        this.$emit('refresh');
      }
    },
    textSubtitleFontSize() {
      if (this.initialized) {
        this.$set(this.container, 'textSubtitleFontSize', this.textSubtitleFontSize && `${this.textSubtitleFontSize}px`);
        this.$emit('refresh');
      }
    },
    textSubtitleStyle: {
      deep: true,
      handler(value, previous) {
        if (this.initialized) {
          this.applyStyleToggles(value, previous, 'textSubtitleFontWeight', 'textSubtitleFontStyle');
          this.$emit('refresh');
        }
      }
    },
    iconColor() {
      if (this.initialized) {
        this.$set(this.container, 'iconColor', this.iconColor || null);
        this.$emit('refresh');
      }
    },
    enabled() {
      if (this.initialized) {
        if (this.enabled) {
          // The Icon row is never pre-filled: a stored icon colour is an override of the platform's
          this.textTitleColor =  '#20282C';
          this.textTitleFontSize = 20;
          this.textTitleStyle = ['bold'];
          this.textHeaderColor = '#707070';
          this.textHeaderStyle = [];
          this.textHeaderFontSize = 18;
          this.textColor = '#20282C';
          this.textStyle = [];
          this.textFontSize = 16;
          this.textSubtitleColor = '#707070';
          this.textSubtitleStyle = [];
          this.textSubtitleFontSize = 12;
        } else {
          this.textTitleColor = null;
          this.textTitleFontSize = null;
          this.textTitleStyle = null;
          this.textHeaderColor = null;
          this.textHeaderStyle = null;
          this.textHeaderFontSize = null;
          this.textColor = null;
          this.textStyle = null;
          this.textFontSize = null;
          this.textSubtitleColor = null;
          this.textSubtitleStyle = null;
          this.textSubtitleFontSize = null;
          this.iconColor = null;
          if (this.textBackground) {
            // The background inputs are hidden with the rows, so their own switch cannot clear them
            this.clearTextBackground('Title');
            this.clearTextBackground('Header');
          }
        }
      }
    },
  },
  created() {
    // The built-in icon colour as the stylesheet renders it: the grey the branding emits, configurable per deployment
    this.defaultIconColor = window.getComputedStyle?.(document.documentElement)?.getPropertyValue?.('--allPagesGreyColorLighten1')?.trim?.() || this.defaultIconColor;
    this.container = this.value;

    this.textTitleColor = this.container.textTitleColor;
    this.textTitleFontSize = this.container.textTitleFontSize?.replace?.('px', '');
    this.textTitleStyle = (this.container.textTitleFontWeight || this.container.textTitleFontStyle) && [] || null;
    if (this.container.textTitleFontWeight === 'bold') {
      this.textTitleStyle.push('bold');
    }
    if (this.container.textTitleFontStyle === 'italic') {
      this.textTitleStyle.push('italic');
    }

    this.textHeaderColor = this.container.textHeaderColor;
    this.textHeaderFontSize = this.container.textHeaderFontSize?.replace?.('px', '');
    this.textHeaderStyle = (this.container.textHeaderFontWeight || this.container.textHeaderFontStyle) && [] || null;
    if (this.container.textHeaderFontWeight === 'bold') {
      this.textHeaderStyle.push('bold');
    }
    if (this.container.textHeaderFontStyle === 'italic') {
      this.textHeaderStyle.push('italic');
    }

    this.textColor = this.container.textColor;
    this.textFontSize = this.container.textFontSize?.replace?.('px', '');
    this.textStyle = (this.container.textFontWeight || this.container.textFontStyle) && [] || null;
    if (this.container.textFontWeight === 'bold') {
      this.textStyle.push('bold');
    }
    if (this.container.textFontStyle === 'italic') {
      this.textStyle.push('italic');
    }

    this.textSubtitleColor = this.container.textSubtitleColor;
    this.textSubtitleFontSize = this.container.textSubtitleFontSize?.replace?.('px', '');
    this.textSubtitleStyle = (this.container.textSubtitleFontWeight || this.container.textSubtitleFontStyle) && [] || null;
    if (this.container.textSubtitleFontWeight === 'bold') {
      this.textSubtitleStyle.push('bold');
    }
    if (this.container.textSubtitleFontStyle === 'italic') {
      this.textSubtitleStyle.push('italic');
    }

    this.iconColor = this.container.iconColor || null;

    this.enabled = !!this.textTitleColor || !!this.textHeaderColor || !!this.textColor || !!this.textSubtitleColor || !!this.iconColor;
    if (this.rowsShown) {
      // A row storing no weight nor style shows its toggles unpressed and stores nothing until one is clicked
      this.textTitleStyle = this.textTitleStyle || [];
      this.textHeaderStyle = this.textHeaderStyle || [];
      this.textStyle = this.textStyle || [];
      this.textSubtitleStyle = this.textSubtitleStyle || [];
    }
    this.$nextTick().then(() => this.initialized = true);
  },
  methods: {
    pickerColor(color) {
      const value = String(color || '').trim();
      return this.pickerColorPattern.test(value) ? value : null;
    },
    // The stored weight or style of a text row: none while the Text options are off (a null style), so the
    // application's own default applies; else the toggled value, or 'normal' when the toggle is not pressed
    styleValue(styles, style) {
      if (!styles) {
        return null;
      }
      return styles.includes?.(style) ? style : 'normal';
    },
    clearTextBackground(typePrefix) {
      ['Color', 'Image', 'Effect', 'Position', 'Size', 'Repeat', 'Padding', 'Radius']
        .forEach(property => this.$set(this.container, `text${typePrefix}Background${property}`, null));
    },
    // Stores what a row's toggles changed: each toggle its own value, so pressing Italic leaves a weight that is
    // not stored unstored; both when the row is switched on or off (a null style before or after)
    applyStyleToggles(styles, previous, weightKey, styleKey) {
      const replaced = !styles || !previous || styles === previous;
      if (replaced || styles.includes('bold') !== previous.includes('bold')) {
        this.$set(this.container, weightKey, this.styleValue(styles, 'bold'));
      }
      if (replaced || styles.includes('italic') !== previous.includes('italic')) {
        this.$set(this.container, styleKey, this.styleValue(styles, 'italic'));
      }
    },
  },
};
</script>