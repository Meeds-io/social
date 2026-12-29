<template>
  <v-dialog
    ref="dialog"
    v-model="dialog"
    :width="width"
    :persistent="persistent"
    content-class="uiPopup"
    max-width="100vw">
    <v-card
      ref="card"
      :aria-labelledby="titleId"
      class="elevation-12"
      role="dialog"
      aria-modal="true">
      <div class="ignore-vuetify-classes popupHeader ClearFix">
        <button
          :aria-label="$t('label.close')"
          type="button"
          class="uiIconClose pull-right no-border pa-0 transparent clickable"
          @click="close"></button>
        <span :id="titleId" class="ignore-vuetify-classes PopupTitle popupTitle text-truncate">{{ title }}</span>
      </div>
      <slot></slot>
      <v-card-actions v-if="!hideActions">
        <v-spacer />
        <button
          v-if="okLabel"
          ref="okButton"
          :disabled="loading"
          :loading="loading"
          class="ignore-vuetify-classes btn btn-primary me-2"
          @click="close">
          {{ okLabel }}
        </button>
        <v-spacer />
      </v-card-actions>
    </v-card>
  </v-dialog>
</template>

<script>
export default {
  props: {
    title: {
      type: String,
      default: ''
    },
    loading: {
      type: Boolean,
      default: function() {
        return false;
      },
    },
    okLabel: {
      type: String,
      default: function() {
        return 'ok';
      },
    },
    hideActions: {
      type: Boolean,
      default: function() {
        return false;
      },
    },
    persistent: {
      type: Boolean,
      default: function() {
        return false;
      },
    },
    width: {
      type: String,
      default: function() {
        return '500px';
      },
    },
  },
  data: () => ({
    dialog: false,
    opener: null,
  }),
  computed: {
    titleId() {
      return `exoModalTitle${this._uid}`;
    },
  },
  watch: {
    dialog() {
      if (this.dialog) {
        // the control that opened it, which a click does not always leave focused: see ActivationOrigin.js
        this.opener = this.$activationOrigin?.element() || document.activeElement;
        this.$openingKeystrokeGuard.ignore(this.guardOpeningKeystroke);
        this.focusFirstControl();
        this.$emit('dialog-opened');
        this.openModal();
      } else {
        this.$openingKeystrokeGuard.stop(this.guardOpeningKeystroke);
        this.restoreFocus();
        this.$emit('dialog-closed');
        this.closeModal();
      }
    }
  },
  created() {
    document.addEventListener('keydown', this.closeOnEscape);
  },
  mounted() {
    // a dialog of an application that keeps its light display keeps it once moved out of the application
    if (this.$root.lightOnly
        || this.$el.closest?.('[data-display-mode="light"]:not(html)')
        || this.$root.$el?.closest?.('[data-display-mode="light"]:not(html)')) {
      this.$el.setAttribute('data-display-mode', 'light');
    }
    if (this.$el.closest('.layout-sticky-application')) {
      document.querySelector('#vuetify-apps').appendChild(this.$el);
    }
  },
  beforeDestroy() {
    this.closeModal();
    document.removeEventListener('keydown', this.closeOnEscape);
    this.$openingKeystrokeGuard.stop(this.guardOpeningKeystroke);
  },
  methods: {
    openModal() {
      this.modalOpenedSent = true;
      document.dispatchEvent(new CustomEvent('modalOpened', {detail: {dialog: this}}));
      this.$nextTick(this.moveContentLast);
    },
    closeModal() {
      // once per modalOpened, whichever of closing and destroying comes first
      if (this.modalOpenedSent) {
        this.modalOpenedSent = false;
        document.dispatchEvent(new CustomEvent('modalClosed', {detail: {dialog: this}}));
      }
    },
    moveContentLast() {
      // Vuetify attaches the content only once: move it last at each opening, to win over a dialog at the same z-index
      const content = this.$refs.dialog?.$refs.content;
      content?.parentNode?.appendChild(content);
    },
    guardOpeningKeystroke(event) {
      this.$openingKeystrokeGuard.handle(event, this.guardOpeningKeystroke);
    },
    open() {
      this.dialog = true;
    },
    close() {
      this.dialog = false;
    },
    closeOnEscape(event) {
      if (event.key === 'Escape') {
        this.close();
      }
    },
    // after Vuetify has moved the focus to the dialog content
    focusFirstControl() {
      window.setTimeout(() => {
        if (this.dialog) {
          const control = this.$refs.card?.$el?.querySelector('input, select, textarea, a[href], [tabindex="0"], .v-card__actions button')
            || this.$refs.okButton;
          control?.focus();
        }
      }, 100);
    },
    restoreFocus() {
      const opener = this.opener;
      this.opener = null;
      window.setTimeout(() => {
        // only when the focus was not moved elsewhere meanwhile, and back to an opener still shown
        const active = document.activeElement;
        const focusLost = !active || active === document.body || active.closest?.('.v-dialog');
        if (focusLost && opener && document.body.contains(opener) && opener.getClientRects().length) {
          opener.focus();
        }
      }, 50);
    },
  }
};
</script>
