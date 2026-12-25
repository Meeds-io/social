<template>
  <v-app>
    <v-fade-transition>
      <v-overlay
        v-show="overlay"
        :z-index="zIndex"
        id="drawers-overlay"
        absolute />
    </v-fade-transition>
  </v-app>
</template>
<script>
const MAX_Z_INDEX_UNDER_DRAWERS = 1038;

export default {
  data: () => ({
    openedModals: 0,
    openedDrawers: 0,
    uiPortalApplicationElement: null,
    drawerZIndex: 1035,
    // Mirrors @zindexModal, the plane the skin clamps an active Vuetify dialog
    // to inside #vuetify-apps, exactly as drawerZIndex mirrors @zindexDrawer
    modalZIndex: 1050,
    aboveDialog: false,
  }),
  computed: {
    /**
     * Computes the z-index of the shared drawers mask, which has to paint above
     * everything it dims and below the topmost opened drawer.
     * Its base plane is the drawer plane, unless the drawers were opened while
     * a Vuetify dialog was active: such a dialog is clamped by the skin to
     * @zindexModal, above the drawer plane, so basing the mask on the drawer
     * plane would bury it under the dialog instead of dimming it. In that case
     * the modal plane is used as base, which keeps the mask above the dialog
     * and still below a drawer climbing to @zindexSnackBar.
     * @returns {Number} z-index to apply on the mask
     */
    zIndex() {
      const baseZIndex = this.aboveDialog ? this.modalZIndex : this.drawerZIndex - 1;
      const zIndex = this.overlay ? (baseZIndex + (this.openedDrawers || 0)) : baseZIndex;
      // ExoDrawer caps the drawers, so the mask is capped one below them to stay under the topmost one
      return this.aboveDialog ? zIndex : Math.min(zIndex, MAX_Z_INDEX_UNDER_DRAWERS);
    },
    overlay() {
      return this.openedDrawers && !this.openedModals;
    },
  },
  mounted() {
    document.addEventListener('drawerOpened', this.showOverlay);
    document.addEventListener('drawerClosed', this.hideOverlay);
    document.addEventListener('modalOpened', this.modalOpened);
    document.addEventListener('modalClosed', this.modalClosed);
    // Whether an Escape comes from a dialog is decided while the event descends, when that dialog is still active:
    // Vuetify closes the dialog on its own wrapper, so the class is gone by the time the event bubbles to the document
    document.addEventListener('keydown', this.noteEscapeFromDialog, true);
    document.onkeydown = this.closeDisplayedDrawer;
    document.querySelector('#drawers-overlay').onclick = this.closeDisplayedDrawerNoEvent;
    this.uiPortalApplicationElement = document.querySelector('#UIPortalApplication');
    if (this.$utils.getQueryParam('mask') === 'true') {
      document.addEventListener('mouseover', this.showOverlay);
      document.addEventListener('mouseout', this.forceHideOverlay);
    }
  },
  methods: {
    closeDisplayedDrawerNoEvent() {
      this.closeDisplayedDrawer();
    },
    closeDisplayedDrawer(event) {
      if (this.openedDrawers && (!event || (event.key === 'Escape' && this.escapeFromDialog !== event))) {
        this.closeDisplayedDrawerEffectively();
      }
    },
    noteEscapeFromDialog(event) {
      if (event.key === 'Escape') {
        this.escapeFromDialog = this.isInDialogKeepingDrawerOpen(event.target) ? event : null;
      }
    },
    isInDialogKeepingDrawerOpen(element) {
      // An Escape pressed in a dialog never closes the drawer it was opened from: the dialog closes itself, or ignores
      // Escape when it is persistent. The drawer's own close confirmation is the exception, dismissed by
      // ExoDrawer#close. A drawer opened above a dialog holds the focus, so its Escape still closes it.
      // The focus may be on the dialog's wrapper, which Vuetify focuses when the dialog opens, not inside the dialog.
      const dialogContent = element?.closest?.('.v-dialog__content--active');
      return !!dialogContent && !dialogContent.querySelector('.drawerCloseConfirmDialog');
    },
    closeDisplayedDrawerEffectively() {
      document.dispatchEvent(new CustomEvent('closeDisplayedDrawer'));
    },
    /**
     * Displays the shared mask when a drawer delegating its overlay to this
     * component is opened.
     * Probes the DOM for an active Vuetify dialog at that very moment, with the
     * same selector and in the same tick as ExoDrawer does when it decides to
     * climb above such a dialog, so that a drawer and its mask can never
     * disagree on which plane they are being displayed on.
     * @param {CustomEvent} event 'drawerOpened' event, its detail being true
     *          when the drawer displays an overlay of its own
     * @returns {void}
     */
    showOverlay(event) {
      this.uiPortalApplicationElement.classList.add('decrease-z-index');
      const showOverlay = !event?.detail;
      if (showOverlay) {
        this.aboveDialog = !!document.querySelector('.v-dialog--active');
        window.setTimeout(() => {
          this.openedDrawers += 1;
        }, 10);
      } else {
        window.setTimeout(() => {
          const openedOverlay = document.querySelector('.PORTLET-FRAGMENT .v-overlay--active');
          if (openedOverlay) {
            openedOverlay.onclick = this.closeDisplayedDrawerEffectively;
          }
        }, 200);
      }
    },
    forceHideOverlay() {
      this.openedDrawers = 1;
      this.hideOverlay();
    },
    /**
     * Hides the shared mask when a drawer delegating its overlay to this
     * component is closed, and gives the mask its drawer plane back once the
     * last drawer is closed.
     * @param {CustomEvent} event 'drawerClosed' event, its detail being true
     *          when the drawer displays an overlay of its own
     * @returns {void}
     */
    hideOverlay(event) {
      const showOverlay = !event?.detail;
      if (showOverlay && this.openedDrawers > 0) {
        window.setTimeout(() => {
          this.openedDrawers -= 1;
          if (this.openedDrawers === 0) {
            this.aboveDialog = false;
            this.uiPortalApplicationElement.classList.remove('decrease-z-index');
          }
        }, 10);
      }
    },
    modalOpened() {
      this.openedModals += 1;
    },
    modalClosed() {
      if (this.openedModals > 0) {
        this.openedModals -= 1;
      }
      // once the closing dialog has lost its active class, the drawers may no longer be above any
      this.$nextTick(() => {
        if (!document.querySelector('.v-dialog--active')) {
          this.aboveDialog = false;
        }
      });
    },
  },
};
</script>