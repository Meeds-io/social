<template>
  <v-navigation-drawer
    v-model="drawer"
    :right="rightDrawer"
    :left="leftDrawer"
    :bottom="bottomDrawer"
    :class="{
      'd-none d-sm-flex': !drawer,
      'v-navigation-drawer--is-mobile snippet-mobile-menu rounded-tr-xl rounded-tl-xl pt-5': bottom,
      'layout-drawer': isBrandingLayout,
      'z-index-snackbar': !dialogsAbove.length && increaseZindex,
      'z-index-modal': dialogsAbove.length && increaseZindex && dialogBelow,
    }"
    :style="{
      'z-index': zIndex,
    }"
    :absolute="!fixed"
    :fixed="fixed"
    :width="width"
    :hide-overlay="!showOverlay"
    temporary
    touchless
    stateless
    height="100%"
    max-height="100%"
    max-width="100vw"
    class="drawerParent overflow-initial"
    ref="drawerParent"
    :role="isDialog() ? 'dialog' : null"
    :aria-modal="isDialog() ? 'true' : null"
    :aria-labelledby="isDialog() && $slots.title ? titleElementId : null"
    :aria-label="isDialog() && !$slots.title ? ariaLabel : null"
    tabindex="0"
    @keydown.native.tab="trapFocus">
    <div
      v-if="initialized || eager"
      class="pa-0 fill-width fill-height">
      <v-layout class="fill-height" column>
        <template v-if="$slots.title">
          <v-flex class="mx-0 drawerHeader flex-grow-0">
            <v-list-item class="px-0">
              <v-card
                v-if="expand && $slots.fullAppLeftTitle"
                :width="drawerWidth"
                :max-width="drawerWidth"
                :class="fullAppLeftBackgroundClass"
                min-height="60"
                class="px-4 border-box-sizing text-title d-flex align-center"
                flat>
                <slot name="fullAppLeftTitle"></slot>
              </v-card>
              <v-list-item-action v-if="goBackButton && !useFilter" class="drawerIcons ps-1 me-2">
                <v-btn
                  :aria-label="$t('label.back')"
                  :title="$t('label.back')"
                  icon
                  @click="goBack">
                  <v-icon aria-hidden="true" size="20">
                    {{ $vuetify.rtl && 'fa fa-arrow-right' || 'fa fa-arrow-left' }}
                  </v-icon>
                </v-btn>
              </v-list-item-action>
              <v-list-item-content :class="goBackButton ? 'ps-2' : 'ps-4'" class="drawerTitle align-start text-title">
                <!-- kept while the filter field replaces it: it still names the drawer -->
                <div
                  v-show="!showFilter"
                  :id="titleElementId"
                  class="text-truncate full-width">
                  <slot name="title"></slot>
                </div>
                <v-text-field
                  ref="filter"
                  v-if="showFilter"
                  v-model="filterText"
                  :placeholder="resolvedFilterPlaceholder"
                  :aria-label="resolvedFilterPlaceholder"
                  class="d-flex my-0 ms-0 me-4 pa-0"
                  hide-details
                  @focus="filterFocused = true"
                  @blur="filterFocused = false">
                  <template #prepend-inner>
                    <v-icon
                      :class="{'primary--text': !!filterText || filterFocused }"
                      class="mt-1"
                      size="16">
                      fa-filter
                    </v-icon>
                  </template>
                  <template #prepend>
                    <v-btn
                      :aria-label="$t('label.back')"
                      :title="$t('label.back')"
                      icon
                      class="pa-0 mb-n6px mx-0 mt-0"
                      @click="showFilter = !showFilter">
                      <v-icon
                        aria-hidden="true"
                        class="icon-default-color"
                        size="20">
                        fa-arrow-left
                      </v-icon>
                    </v-btn>
                  </template>
                  <template
                    v-if="!!filterText"
                    #append>
                    <v-btn
                      :aria-label="$t('label.clear')"
                      :title="$t('label.clear')"
                      class="pa-0 mt-1 mx-0 mb-0"
                      width="24"
                      height="24"
                      icon
                      @click="filterText = ''">
                      <v-icon
                        aria-hidden="true"
                        class="primary--text"
                        size="16">
                        fa-times
                      </v-icon>
                    </v-btn>
                  </template>
                </v-text-field>
              </v-list-item-content>
              <v-list-item-action
                v-if="!showFilter"
                class="drawerIcons align-end d-flex flex-row pe-3">
                <slot name="titleIcons"></slot>
                <v-btn
                  v-if="useFilter"
                  :aria-label="$t('label.filter')"
                  :title="$t('label.filter')"
                  icon
                  @click="openFilter">
                  <v-icon
                    aria-hidden="true"
                    :class="{
                      'primary--text': !!filterText,
                      'icon-default-color': !filterText
                    }"
                    size="20">
                    fa-filter
                  </v-icon>
                </v-btn>
                <slot v-if="hasExpandActionSlot" name="expandAction"></slot>
                <v-btn
                  v-else-if="allowExpand && !isMobile"
                  :aria-label="expandTooltip"
                  :title="expandTooltip"
                  icon
                  @click="toogleExpand">
                  <v-icon
                    aria-hidden="true"
                    v-text="expandIcon"
                    size="20" />
                </v-btn>
                <v-btn
                  v-if="!hideClose"
                  :aria-label="$t('label.close')"
                  :title="$t('label.close')"
                  icon
                  @click="close()">
                  <v-icon
                    aria-hidden="true"
                    class="icon-default-color"
                    size="20">
                    fa-times
                  </v-icon>
                </v-btn>
              </v-list-item-action>
            </v-list-item>
          </v-flex>
          <v-divider :class="!drawerLoading && d-hidden" class="my-0" />
          <div v-if="drawerLoading" class="position-relative z-index-two">
            <v-progress-linear
              indeterminate
              color="primary"
              class="position-absolute" />
          </div>
        </template>
        <v-flex class="flex-grow-1 border-box-sizing overflow-hidden">
          <div class="d-flex flex-row fill-height">
            <v-card
              v-if="expand && $slots.fullAppLeftContent"
              :width="drawerWidth"
              :class="fullAppLeftBackgroundClass"
              class="flex-grow-0 flex-shrink-0 fill-height overflow-x-auto overflow-y-auto specific-scrollbar"
              flat>
              <slot name="fullAppLeftContent"></slot>
            </v-card>
            <div class="d-flex flex-column fill-height flex-grow-1 flex-shrink-1 overflow-hidden">
              <div
                v-show="$slots.content"
                :class="{
                  'overflow-x-auto': !noXScroll,
                  'overflow-x-hidden': noXScroll,
                  'overflow-y-auto': !noYScroll,
                  'overflow-y-hidden': noYScroll,
                  'pt-4': bottomDrawer,
                }"
                class="drawerContent flex-grow-1 flex-shrink-1 fill-height specific-scrollbar">
                <slot name="content"></slot>
                <attachments-draggable-zone />
              </div>
              <v-divider
                v-show="$slots.footer && !hideFooterDivider"
                class="my-0" />
              <v-flex
                v-show="$slots.footer"
                :class="footerClass"
                class="drawerFooter border-box-sizing flex-grow-0 px-4 py-3">
                <slot v-if="$slots.footer" name="footer"></slot>
              </v-flex>
            </div>
          </div>
        </v-flex>
        <exo-confirm-dialog
          v-if="confirmClose"
          ref="closeConfirmDialog"
          :title="confirmCloseLabels.title"
          :message="confirmCloseLabels.message"
          :ok-label="confirmCloseLabels.ok"
          :cancel-label="confirmCloseLabels.cancel"
          content-class="drawerCloseConfirmDialog"
          persistent
          @ok="confirmCloseDrawer" />
      </v-layout>
    </div>
  </v-navigation-drawer>
</template>
<script>
const FOCUSABLE_SELECTOR = 'a[href], button:not([disabled]), input:not([disabled]):not([type="hidden"]), select:not([disabled]), textarea:not([disabled]), [contenteditable="true"], [tabindex]:not([tabindex="-1"])';
// The highest z-index under the mask of an active dialog, which the skin puts at 1040
const MAX_Z_INDEX_UNDER_DIALOGS = 1039;

export default {
  props: {
    value: {
      type: Boolean,
      default: () => false,
    },
    right: {
      type: Boolean,
      default: () => false,
    },
    left: {
      type: Boolean,
      default: () => false,
    },
    bottom: {
      type: Boolean,
      default: () => false,
    },
    fixed: {
      type: Boolean,
      default: () => false,
    },
    attached: {
      type: Boolean,
      default: () => false,
    },
    eager: {
      type: Boolean,
      default: () => false,
    },
    goBackButton: {
      type: Boolean,
      default: () => false,
    },
    confirmClose: {
      type: Boolean,
      default: () => false,
    },
    drawerWidth: {
      type: String,
      default: () => '420px',
    },
    allowExpand: {
      type: Boolean,
      default: false,
    },
    expanded: {
      type: Boolean,
      default: false,
    },
    hideClose: {
      type: Boolean,
      default: false,
    },
    showOverlay: {
      type: Boolean,
      default: false,
    },
    noExternalOverlay: {
      type: Boolean,
      default: false,
    },
    confirmCloseLabels: {
      type: Object,
      default: () => ({
        title: null,
        message: null,
        ok: null,
        cancel: null,
      }),
    },
    disablePullToRefresh: {
      type: Boolean,
      default: false,
    },
    loading: {
      type: Boolean,
      default: false,
    },
    noXScroll: {
      type: Boolean,
      default: false,
    },
    noYScroll: {
      type: Boolean,
      default: false,
    },
    permanent: {
      type: Boolean,
      default: false,
    },
    isBrandingLayout: {
      type: Boolean,
      default: true,
    },
    hideFooterDivider: {
      type: Boolean,
      default: false,
    },
    useFilter: {
      type: Boolean,
      default: false
    },
    filterPlaceholder: {
      type: String,
      default: null
    },
    footerClass: {
      type: String,
      default: null
    },
    fullAppLeftClass: {
      type: String,
      default: null
    },
    autofocus: {
      type: Boolean,
      default: true
    },
    ariaLabel: {
      type: String,
      default: null
    }
  },
  data: () => ({
    lightScope: null,
    initialized: false,
    drawer: false,
    drawerLoading: false,
    expand: false,
    // the dialogs shown that were opened after this drawer, which stays under them
    dialogsAbove: [],
    // a dialog was shown when the first of them opened: under this drawer when it was raised at its opening
    dialogBelow: false,
    increaseZindex: false,
    drawerZIndex: 1035,
    // the number of drawers opened when this one opened, itself included
    openedRank: 0,
    showFilter: false,
    filterText: '',
    filterFocused: false,
    overlayRegistered: false,
    overlayDetail: false,
    opener: null,
  }),
  computed: {
    titleElementId() {
      return `drawerTitle-${this._uid}`;
    },
    zIndex() {
      // read so that a dialog renders the drawer again, which writes this value back over one set by hand
      this.dialogsAbove.length; // eslint-disable-line no-unused-expressions
      // beyond the cap drawers share one value and follow their DOM order: the opening order, except for an attached one
      return this.drawer
        ? Math.min(this.drawerZIndex + this.openedRank, MAX_Z_INDEX_UNDER_DIALOGS)
        : this.drawerZIndex;
    },
    rightDrawer() {
      return (this.right && eXo.env.portal.orientation === 'ltr') || (this.left && eXo.env.portal.orientation === 'rtl');
    },
    leftDrawer() {
      return !this.rightDrawer && !this.bottomDrawer;
    },
    bottomDrawer() {
      return this.bottom && this.isMobile;
    },
    fullAppLeftBackgroundClass() {
      // The expanded side panel shows the drawer background unless its consumer shades it
      return this.fullAppLeftClass || 'transparent';
    },
    width() {
      return this.expand && '100%' || this.drawerWidth;
    },
    isMobile() {
      return this.$vuetify?.breakpoint?.smAndDown;
    },
    hasExpandActionSlot() {
      return !!(this.$scopedSlots.expandAction || this.$slots.expandAction);
    },
    expandIcon() {
      return this.expand && 'fas fa-compress-alt' || 'fas fa-expand-alt';
    },
    expandTooltip() {
      return this.expand && this.$t('label.collapse') || this.$t('label.expand');
    },
    resolvedFilterPlaceholder() {
      return this.filterPlaceholder || this.$t('label.filter');
    }
  },
  watch: {
    value() {
      if (this.value && !this.drawer) {
        this.open();
      } else if (!this.value && this.drawer) {
        this.close();
      }
    },
    loading() {
      this.drawerLoading = this.loading;
    },
    isMobile: {
      immediate: true,
      handler: function() {
        if (this.isMobile && this.expand) {
          this.expand = false;
        }
      }
    },
    expand() {
      this.$emit('expand-updated', this.expand);
    },
    permanent() {
      if (this.permanent && this.drawer && this.overlayRegistered) {
        this.releaseOverlayRegistration();
      }
    },
    drawer() {
      // the permanent guard covers only the global overlay registry: a
      // permanent (e.g. docked) drawer stays out of the drawers overlay
      // bookkeeping but keeps notifying its own consumer
      if (this.drawer) {
        this.overlayRegistered = !this.permanent;
        if (this.overlayRegistered) {
          this.overlayDetail = this.showOverlay || this.noExternalOverlay;
          document.dispatchEvent(new CustomEvent('drawerOpened', {detail: this.overlayDetail}));
          eXo.openedDrawers.push(this);
        }
        this.openedRank = eXo.openedDrawers?.length || 0;
        if (!this.initialized) {
          this.initialized = true;
        }
        this.$emit('opened');
        if (this.disablePullToRefresh) {
          document.body.style.overscrollBehaviorY = 'contain';
        }
      } else {
        if (this.overlayRegistered) {
          this.releaseOverlayRegistration();
        }
        this.$emit('closed');
        this.restoreOpenerFocus();
        if (this.disablePullToRefresh) {
          document.body.style.overscrollBehaviorY = '';
        }
      }
      if (this.permanent && !this.initialized) {
        this.initialized = true;
      }
      if (this.drawer) {
        this.increaseZindex = !!document.querySelector('.v-dialog--active');
      } else {
        this.dialogsAbove = [];
      }

      this.$emit('input', this.drawer);
      this.expand = this.expanded;
    },
    filterText() {
      this.$emit('filter-updated', this.filterText);
    }
  },
  created() {
    if (!eXo.openedDrawers) {
      eXo.openedDrawers = [];
    }

    document.addEventListener('modalOpened', this.setModalOpened);
    document.addEventListener('modalClosed', this.setModalClosed);
    document.addEventListener('closeAllDrawers', this.close);
    document.addEventListener('closeDisplayedDrawer', this.closeDisplayedDrawer);
    document.addEventListener('close-editor-container', this.closeDisplayedDrawer);
  },
  mounted() {
    if (!this.attached) {
      this.mountOnParent();
    }
  },
  beforeDestroy() {
    document.removeEventListener('modalOpened', this.setModalOpened);
    document.removeEventListener('modalClosed', this.setModalClosed);
    document.removeEventListener('closeAllDrawers', this.close);
    document.removeEventListener('closeDisplayedDrawer', this.closeDisplayedDrawer);
    document.removeEventListener('close-editor-container', this.closeDisplayedDrawer);
    // Vue stops the drawer watcher before it runs, so a removed drawer gives back here what it holds. overlayRegistered
    // also covers a non-permanent drawer closed just before its removal, so it is read before the release clears it
    if (this.drawer || this.overlayRegistered) {
      this.restoreOpenerFocus();
      if (this.disablePullToRefresh) {
        document.body.style.overscrollBehaviorY = '';
      }
    }
    if (this.overlayRegistered) {
      this.releaseOverlayRegistration();
    }
    if (this.drawer) {
      this.drawer = false;
    }
  },
  destroyed() {
    // mountOnParent took the element out of its place: removing an ancestor of that place leaves it in the page
    if (!this.attached) {
      this.$el?.remove?.();
    }
  },
  methods: {
    releaseOverlayRegistration() {
      this.overlayRegistered = false;
      document.dispatchEvent(new CustomEvent('drawerClosed', {detail: this.overlayDetail}));
      if (eXo.openedDrawers) {
        const currentOpenedDrawerIndex = eXo.openedDrawers.indexOf(this);
        if (currentOpenedDrawerIndex >= 0) {
          eXo.openedDrawers.splice(currentOpenedDrawerIndex, 1);
        }
      }
    },
    open() {
      if (!this.drawer) {
        // the control that opened it, which a click does not always leave focused: see ActivationOrigin.js
        this.opener = !this.permanent ? this.$activationOrigin?.element(this.$el) || null : null;
      }
      if (!this.attached) {
        // Re-append the drawer to open in order
        // to ensure to attribute an adequate z-index
        // Which makes it displayed on top of other already
        // opened drawers
        this.mountOnParent();
        this.$nextTick().then(() => this.drawer = true);
        this.expand = this.expanded;
      } else {
        this.drawer = true;
      }
      this.resetFilter();
      if (this.autofocus) {
        this.$nextTick(() => {
          window.setTimeout(() =>
            this.$refs.drawerParent?.$el.focus(), 50);
        });
      }
    },
    restoreOpenerFocus() {
      const opener = this.opener;
      this.opener = null;
      if (!opener) {
        return;
      }
      this.$nextTick(() => {
        const active = document.activeElement;
        // Do not steal focus when it moved elsewhere (e.g. another drawer opened over this one)
        const focusLost = !active || active === document.body || this.$el.contains(active);
        if (focusLost && opener.isConnected && !this.$el.contains(opener)) {
          opener.focus();
        }
      });
    },
    isDialog() {
      // v-navigation-drawer is always rendered temporary: it is a modal
      // dialog unless the consumer docks it (permanent) or leaves it
      // unnamed (a menu rather than a dialog). Not a computed: the slots are not reactive.
      return this.drawer && !this.permanent && !!(this.$slots.title || this.ariaLabel);
    },
    trapFocus(event) {
      if (!this.isDialog()) {
        return;
      }
      const root = this.$refs.drawerParent?.$el;
      if (!root) {
        return;
      }
      // only the first and the last shown focusables matter: each is found by walking from its end of the list
      const focusables = root.querySelectorAll(FOCUSABLE_SELECTOR);
      const isShown = el => el.getClientRects().length > 0 && getComputedStyle(el).visibility !== 'hidden';
      let firstIndex = 0;
      while (firstIndex < focusables.length && !isShown(focusables[firstIndex])) {
        firstIndex++;
      }
      if (firstIndex === focusables.length) {
        event.preventDefault();
        root.focus();
        return;
      }
      let lastIndex = focusables.length - 1;
      while (lastIndex > firstIndex && !isShown(focusables[lastIndex])) {
        lastIndex--;
      }
      const first = focusables[firstIndex];
      const last = focusables[lastIndex];
      const active = document.activeElement;
      if (event.shiftKey && (active === first || active === root)) {
        event.preventDefault();
        last.focus();
      } else if (!event.shiftKey && active === last) {
        event.preventDefault();
        first.focus();
      }
    },
    mountOnParent() {
      // A drawer of an application that keeps its light display keeps it once moved out of the application: decided
      // before the first move, as later opens find the drawer already moved
      if (this.lightScope === null) {
        this.lightScope = !!(this.$root.lightOnly
          || this.$el?.closest?.('[data-display-mode="light"]:not(html)')
          || this.$root.$el?.closest?.('[data-display-mode="light"]:not(html)'));
      }
      if (this.lightScope) {
        this.$el.setAttribute('data-display-mode', 'light');
      }
      // Re-append the drawer to open in order
      // to ensure to attribute an adequate z-index
      // Which makes it displayed on top of other already
      // opened drawers
      document.querySelector('#vuetify-apps').appendChild(this.$el);
    },
    setModalOpened(event) {
      // the drawer stays where it is for a sender that does not name itself, as some add-on dialogs do not yet
      const dialog = event.detail?.dialog;
      if (dialog && this.drawer) {
        if (!this.dialogsAbove.length) {
          // read before the new dialog renders its active class: the drawer then steps down to the dialog plane only
          this.dialogBelow = !!document.querySelector('.v-dialog--active');
        }
        this.dialogsAbove.push(dialog);
      }
    },
    setModalClosed(event) {
      // a dialog opened before this drawer is not in the list: closing it changes nothing
      this.dialogsAbove = this.dialogsAbove.filter(dialog => dialog !== event.detail?.dialog);
    },
    closeDisplayedDrawer() {
      const isLastOpenedDrawer = eXo.openedDrawers.indexOf(this) === eXo.openedDrawers.length - 1;
      const inputTextDisplayed = !!document.getElementById('inputURL');
      if (this.drawer && isLastOpenedDrawer && !inputTextDisplayed) {
        this.close();
      }
    },
    goBack(event) {
      if (this.$listeners?.['go-back']) {
        this.$emit('go-back');
      } else {
        this.close(event);
      }
    },
    close(event) {
      if (this.confirmClose) {
        if (this.$refs.closeConfirmDialog) {
          if (event) {
            event.preventDefault();
            event.stopPropagation();
          }

          if (this.$refs.closeConfirmDialog.dialog) {
            this.$nextTick(this.$refs.closeConfirmDialog.close);
          } else {
            this.$nextTick(this.$refs.closeConfirmDialog.open);
          }
        }
      } else {
        if (event) {
          event.preventDefault();
          event.stopPropagation();
        }

        this.closeEffectively();
      }
    },
    closeEffectively() {
      this.drawer = false;
    },
    confirmCloseDrawer() {
      // the confirmation still holds the focus when the panel closes: it is the one to give it back to the panel's opener
      if (this.opener) {
        this.$refs.closeConfirmDialog?.returnFocusTo(this.opener);
        this.opener = null;
      }
      this.closeEffectively();
      this.$emit('confirm-close');
    },
    startLoading() {
      this.drawerLoading = true;
    },
    endLoading() {
      this.drawerLoading = false;
    },
    toogleExpand() {
      if (!this.isMobile && this.allowExpand) {
        this.expand = !this.expand;
      }
    },
    openFilter() {
      this.showFilter = !this.showFilter;
      this.$nextTick(() => {
        this.$refs?.filter?.focus?.();
      });
    },
    resetFilter() {
      this.showFilter = false;
      this.filterText = '';
    }
  },
};
</script>
