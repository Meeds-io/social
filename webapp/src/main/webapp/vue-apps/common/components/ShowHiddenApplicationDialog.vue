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
  <!-- Asks the editor of an application some users hid whether to show it to them again -->
  <v-dialog
    ref="dialog"
    v-model="dialog"
    content-class="uiPopup layout-drawer show-hidden-application-dialog"
    width="440px"
    max-width="100vw">
    <v-card
      ref="card"
      class="elevation-12 transparent"
      role="alertdialog"
      aria-modal="true"
      :aria-labelledby="titleId"
      :aria-describedby="messageId">
      <div class="ignore-vuetify-classes popupHeader ClearFix layout-drawer">
        <button
          type="button"
          class="uiIconClose pull-right no-border pa-0 transparent clickable"
          :aria-label="$t('label.close')"
          @click="answer('cancel')"></button>
        <span
          :id="titleId"
          class="ignore-vuetify-classes text-title">{{ $t('hiddenApplication.showAgain.title') }}</span>
      </div>
      <v-card-text :id="messageId">
        {{ $t('hiddenApplication.showAgain.message') }}
      </v-card-text>
      <v-card-actions>
        <v-spacer />
        <button
          ref="cancelButton"
          class="showHiddenApplicationCancelButton ignore-vuetify-classes btn me-2"
          @click="answer('cancel')">
          {{ $t('hiddenApplication.showAgain.cancel') }}
        </button>
        <button
          ref="noButton"
          class="showHiddenApplicationNoButton ignore-vuetify-classes btn me-2"
          @click="answer('no')">
          {{ $t('hiddenApplication.showAgain.no') }}
        </button>
        <button
          ref="yesButton"
          class="showHiddenApplicationYesButton ignore-vuetify-classes btn btn-primary"
          @click="answer('yes')">
          {{ $t('hiddenApplication.showAgain.yes') }}
        </button>
      </v-card-actions>
    </v-card>
  </v-dialog>
</template>
<script>
export default {
  data: () => ({
    dialog: false,
    resolve: null,
    confirmed: false,
  }),
  computed: {
    titleId() {
      return `showHiddenApplicationTitle${this._uid}`;
    },
    messageId() {
      return `showHiddenApplicationMessage${this._uid}`;
    },
  },
  watch: {
    dialog() {
      if (this.dialog) {
        this.dialogFocus.open();
        document.dispatchEvent(new CustomEvent('modalOpened'));
      } else {
        // Yes and No both save: the focus then follows the save, as after a confirmation
        this.dialogFocus.close({confirmed: this.confirmed});
        document.dispatchEvent(new CustomEvent('modalClosed'));
        // Closed by an outside click or the escape key: the save is cancelled
        this.answer('cancel');
      }
    },
  },
  created() {
    // the focus contract the platform's confirmation dialogs share: see common/js/DialogFocus.js
    this.dialogFocus = this.$dialogFocus.create({
      content: () => this.$refs.dialog?.$refs?.content || this.$refs.card?.$el,
      defaultButton: () => this.$refs.cancelButton,
    });
  },
  beforeDestroy() {
    this.answer('cancel');
    this.dialogFocus.destroy();
  },
  methods: {
    /**
     * @returns {Promise<string>} the editor's answer: 'yes' to show the
     *          application again to the users who hid it, 'no' to save
     *          without, 'cancel' not to save
     */
    open() {
      this.answer('cancel');
      this.confirmed = false;
      this.dialogFocus.capture();
      this.dialog = true;
      return new Promise(resolve => this.resolve = resolve);
    },
    answer(choice) {
      const resolve = this.resolve;
      this.resolve = null;
      if (resolve) {
        this.confirmed = choice !== 'cancel';
      }
      this.dialog = false;
      resolve?.(choice);
    },
  },
};
</script>
