document.addEventListener('DOMContentLoaded', () => {
    initHeaderSearch();
    initUserDropdown();
    initModals();
    initHorizontalSliders();
    initCardCarousels();
    initWishlistHearts();
    initMapWidgets();
    initHomeMapToggle();
    initSearchMapToggle();
    initPhotoLightbox();
    initLiveBookingQuote();
    initTabs();
    initDetailExtras();
    initAuthForms();
    initGuestSteppers();
});

/* --- CSRF (Spring Security): the token lives in a <meta> tag of the head fragment --- */
function csrfHeaders() {
    const token = document.querySelector('meta[name="_csrf"]');
    const header = document.querySelector('meta[name="_csrf_header"]');
    return token && header ? { [header.content]: token.content } : {};
}

/* --- Login / Register (modal + /login and /register pages) --- */
function setAuthMode(container, mode) {
    container.dataset.authMode = mode;
    container.querySelectorAll('[data-auth-tab]').forEach((tab) => {
        const active = tab.dataset.authTab === mode;
        tab.classList.toggle('active', active);
        tab.setAttribute('aria-selected', String(active));
    });
}

function openAuthModal(mode) {
    const modal = document.getElementById('authModal');
    if (!modal) return;
    const container = modal.querySelector('[data-auth-forms]');
    if (container) setAuthMode(container, mode || 'login');
    modal.classList.add('open');
    const dropdown = document.getElementById('userDropdown');
    if (dropdown) dropdown.classList.remove('open');
    const firstInput = modal.querySelector(`[data-auth-panel="${mode || 'login'}"] input:not([type="hidden"])`);
    if (firstInput) firstInput.focus();
}

function initAuthForms() {
    const path = window.location.pathname;
    const onAuthPage = path === '/login' || path === '/register';
    const here = path + window.location.search;

    document.querySelectorAll('[data-auth-forms]').forEach((container) => {
        setAuthMode(container, container.dataset.authMode || 'login');
        container.querySelectorAll('[data-auth-tab]').forEach((tab) => {
            tab.addEventListener('click', () => setAuthMode(container, tab.dataset.authTab));
        });
    });

    document.querySelectorAll('[data-open-auth]').forEach((btn) => {
        btn.addEventListener('click', () => openAuthModal(btn.dataset.openAuth));
    });

    // After login, return to the page being viewed (unless already on the login page itself).
    if (!onAuthPage) {
        document.querySelectorAll('input[data-fill-return-url]').forEach((input) => {
            if (!input.value) input.value = here;
        });
        document.querySelectorAll('[data-google-link]').forEach((link) => {
            link.href = `/auth/google?returnUrl=${encodeURIComponent(here)}`;
        });
    }

    document.querySelectorAll('form[data-auth-register]').forEach((form) => {
        const confirm = form.elements.confirmPassword;
        if (!confirm) return;
        confirm.addEventListener('input', () => confirm.setCustomValidity(''));
        form.addEventListener('submit', (e) => {
            if (form.elements.password.value !== confirm.value) {
                e.preventDefault();
                confirm.setCustomValidity('Mật khẩu nhập lại không khớp.');
                confirm.reportValidity();
            }
        });
    });
}

function showToast(message) {
    const container = document.getElementById('toastContainer');
    if (!container) return;
    const toast = document.createElement('div');
    toast.className = 'toast-item';
    toast.innerHTML = `<i class="fa-solid fa-circle-info"></i><span>${message}</span>`;
    container.appendChild(toast);
    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transition = 'opacity 0.2s ease';
        setTimeout(() => toast.remove(), 220);
    }, 2600);
}

/* --- Header Expandable Search --- */
function initHeaderSearch() {
    const compactBar = document.getElementById('compactSearchBar');
    const panel = document.getElementById('expandedSearchPanel');
    const backdrop = document.getElementById('searchBackdrop');
    if (!compactBar || !panel) return;

    const closePanel = () => {
        panel.classList.remove('open');
        if (backdrop) backdrop.classList.remove('open');
    };

    const togglePanel = () => {
        const willOpen = !panel.classList.contains('open');
        panel.classList.toggle('open', willOpen);
        if (backdrop) backdrop.classList.toggle('open', willOpen);
        if (willOpen) {
            const locInput = document.getElementById('espLocation');
            if (locInput) locInput.focus();
        }
    };

    compactBar.addEventListener('click', togglePanel);
    compactBar.addEventListener('keydown', (e) => {
        if (e.key === 'Enter' || e.key === ' ') {
            e.preventDefault();
            togglePanel();
        }
    });

    if (backdrop) {
        backdrop.addEventListener('click', closePanel);
    }

    document.querySelectorAll('.quick-dest-chip[data-dest]').forEach((chip) => {
        chip.addEventListener('click', () => {
            const locInput = document.getElementById('espLocation');
            if (locInput) locInput.value = chip.dataset.dest || '';
        });
    });
}

/* --- User Dropdown --- */
function initUserDropdown() {
    const btn = document.getElementById('userMenuBtn');
    const dropdown = document.getElementById('userDropdown');
    if (!btn || !dropdown) return;

    btn.addEventListener('click', (e) => {
        e.stopPropagation();
        const isOpen = dropdown.classList.toggle('open');
        btn.setAttribute('aria-expanded', String(isOpen));
    });

    document.addEventListener('click', (e) => {
        if (!dropdown.contains(e.target) && !btn.contains(e.target)) {
            dropdown.classList.remove('open');
            btn.setAttribute('aria-expanded', 'false');
        }
    });
}

/* --- Modals --- */
function initModals() {
    const openModal = (id) => {
        const el = document.getElementById(id);
        if (el) el.classList.add('open');
    };
    const closeModal = (id) => {
        const el = document.getElementById(id);
        if (el) el.classList.remove('open');
    };

    const bindTrigger = (btnId, modalId) => {
        const btn = document.getElementById(btnId);
        if (btn) btn.addEventListener('click', () => openModal(modalId));
    };

    bindTrigger('openAuthModalBtn', 'authModal');
    bindTrigger('openRegionModalBtn', 'regionModal');
    bindTrigger('openFilterModalBtn', 'filterModal');
    bindTrigger('openNewListingModalBtn', 'newListingModal');
    bindTrigger('openMessageHostBtn', 'messageHostModal');

    document.querySelectorAll('.open-region-modal').forEach((btn) => {
        btn.addEventListener('click', () => openModal('regionModal'));
    });

    document.querySelectorAll('[data-close-modal]').forEach((btn) => {
        btn.addEventListener('click', () => closeModal(btn.dataset.closeModal));
    });

    document.querySelectorAll('.modal-overlay').forEach((overlay) => {
        overlay.addEventListener('click', (e) => {
            if (e.target === overlay) overlay.classList.remove('open');
        });
    });

    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') {
            document.querySelectorAll('.modal-overlay.open').forEach((m) => m.classList.remove('open'));
            const panel = document.getElementById('expandedSearchPanel');
            const backdrop = document.getElementById('searchBackdrop');
            if (panel) panel.classList.remove('open');
            if (backdrop) backdrop.classList.remove('open');
        }
    });
}

/* --- Multi-Section Horizontal Sliders --- */
function initHorizontalSliders() {
    document.querySelectorAll('[data-slider-section]').forEach((section) => {
        const track = section.querySelector('.slider-track');
        const prevBtn = section.querySelector('.prev-btn');
        const nextBtn = section.querySelector('.next-btn');
        if (!track || !prevBtn || !nextBtn) return;

        const updateArrows = () => {
            prevBtn.disabled = track.scrollLeft <= 6;
            const maxScroll = track.scrollWidth - track.clientWidth;
            nextBtn.disabled = maxScroll <= 6 || track.scrollLeft >= maxScroll - 6;
        };

        const step = () => Math.max(260, track.clientWidth * 0.72);

        nextBtn.addEventListener('click', () => {
            track.scrollBy({ left: step(), behavior: 'smooth' });
        });
        prevBtn.addEventListener('click', () => {
            track.scrollBy({ left: -step(), behavior: 'smooth' });
        });

        track.addEventListener('scroll', updateArrows);
        window.addEventListener('resize', updateArrows);
        updateArrows();
    });
}

/* --- Mini Card Image Carousels --- */
function initCardCarousels() {
    document.querySelectorAll('[data-card-carousel]').forEach((box) => {
        const slides = box.querySelectorAll('.card-slide-img');
        const dots = box.querySelectorAll('.card-dot-ind');
        const prev = box.querySelector('.card-nav-prev');
        const next = box.querySelector('.card-nav-next');
        if (slides.length <= 1) {
            if (prev) prev.style.display = 'none';
            if (next) next.style.display = 'none';
            return;
        }

        let idx = 0;
        const showSlide = (newIdx) => {
            idx = (newIdx + slides.length) % slides.length;
            slides.forEach((s, i) => s.classList.toggle('active', i === idx));
            dots.forEach((d, i) => d.classList.toggle('active', i === idx));
        };

        if (prev) {
            prev.addEventListener('click', (e) => {
                e.preventDefault();
                e.stopPropagation();
                showSlide(idx - 1);
            });
        }
        if (next) {
            next.addEventListener('click', (e) => {
                e.preventDefault();
                e.stopPropagation();
                showSlide(idx + 1);
            });
        }
    });
}

/* --- AJAX Wishlist Heart Toggle --- */
function initWishlistHearts() {
    const toggleButtons = document.querySelectorAll('.heart-btn, .detail-heart-btn');
    toggleButtons.forEach((btn) => {
        btn.addEventListener('click', async (e) => {
            e.preventDefault();
            e.stopPropagation();
            const homestayId = btn.dataset.homestayId;
            if (!homestayId) return;

            try {
                const res = await fetch(`/api/wishlist/toggle/${homestayId}`, {
                    method: 'POST',
                    headers: csrfHeaders()
                });
                if (res.status === 401) {
                    showToast('Vui lòng đăng nhập để lưu vào Danh sách yêu thích');
                    openAuthModal('login');
                    return;
                }
                if (!res.ok) return;
                const data = await res.json();
                const isFav = Boolean(data.favorite);

                // Sync all heart buttons matching this homestay ID on the page
                document.querySelectorAll(`[data-homestay-id="${homestayId}"]`).forEach((target) => {
                    const icon = target.querySelector('i');
                    if (target.classList.contains('heart-btn')) {
                        target.classList.toggle('favorited', isFav);
                    }
                    if (icon) {
                        icon.classList.toggle('fa-solid', isFav);
                        icon.classList.toggle('fa-regular', !isFav);
                        if (target.classList.contains('detail-heart-btn')) {
                            icon.style.color = isFav ? 'var(--airbnb-pink)' : '';
                            const label = target.querySelector('span');
                            if (label) label.textContent = isFav ? 'Đã lưu' : 'Lưu';
                        }
                    }
                });

                const badge = document.getElementById('headerWishlistCount');
                if (badge && typeof data.wishlistCount === 'number') {
                    badge.textContent = String(data.wishlistCount);
                }

                showToast(isFav ? 'Đã lưu vào Danh sách yêu thích' : 'Đã xóa khỏi Danh sách yêu thích');
            } catch (err) {
                console.error(err);
            }
        });
    });
}

/* --- Interactive Vietnam Map Pins --- */
function initMapWidgets() {
    document.querySelectorAll('[data-map-widget]').forEach((widget) => {
        const pins = widget.querySelectorAll('.map-price-pin');
        const popup = widget.querySelector('[data-map-popup]');
        if (!popup || pins.length === 0) return;

        const pImg = popup.querySelector('[data-popup-img]');
        const pProv = popup.querySelector('[data-popup-province]');
        const pStar = popup.querySelector('[data-popup-star]');
        const pTitle = popup.querySelector('[data-popup-title]');
        const pPrice = popup.querySelector('[data-popup-price]');
        const pLink = popup.querySelector('[data-popup-link]');

        const activatePin = (pin) => {
            pins.forEach((p) => p.classList.remove('active'));
            pin.classList.add('active');
            pImg.src = pin.dataset.img || '';
            pProv.textContent = pin.dataset.province || '';
            pStar.textContent = pin.dataset.star || '';
            pTitle.textContent = pin.dataset.title || '';
            pPrice.textContent = (pin.dataset.price || '') + ' / đêm';
            pLink.href = `/homestay/${pin.dataset.id}`;
            popup.classList.add('open');
        };

        pins.forEach((pin) => {
            pin.addEventListener('click', () => activatePin(pin));
        });

        // Show first listing preview by default
        activatePin(pins[0]);
    });
}

/* --- Home Floating Map Toggle --- */
function initHomeMapToggle() {
    const btn = document.getElementById('toggleHomeMapBtn');
    const listPane = document.getElementById('homeListingsPane');
    const mapPane = document.getElementById('homeMapPane');
    if (!btn || !listPane || !mapPane) return;

    let showingMap = false;
    btn.addEventListener('click', () => {
        showingMap = !showingMap;
        listPane.style.display = showingMap ? 'none' : 'block';
        mapPane.style.display = showingMap ? 'block' : 'none';
        btn.innerHTML = showingMap
            ? '<span>Hiện danh sách</span><i class="fa-solid fa-list"></i>'
            : '<span>Hiện bản đồ</span><i class="fa-solid fa-map"></i>';
        window.scrollTo({ top: 0, behavior: 'smooth' });
    });
}

/* --- Search Split Map Toggle --- */
function initSearchMapToggle() {
    const btn = document.getElementById('toggleSearchMapBtn');
    const layout = document.getElementById('searchSplitLayout');
    if (!btn || !layout) return;

    btn.addEventListener('click', () => {
        const hidden = layout.classList.toggle('map-hidden');
        const span = btn.querySelector('span');
        if (span) span.textContent = hidden ? 'Hiện bản đồ' : 'Ẩn bản đồ';
    });
}

/* --- Photo Lightbox on Detail Page --- */
function initPhotoLightbox() {
    const lightbox = document.getElementById('photoLightbox');
    const source = document.getElementById('lightboxPhotosSource');
    const imgEl = document.getElementById('lightboxImg');
    const counterEl = document.getElementById('lightboxCounter');
    const closeBtn = document.getElementById('closeLightboxBtn');
    const prevBtn = document.getElementById('lightboxPrevBtn');
    const nextBtn = document.getElementById('lightboxNextBtn');
    if (!lightbox || !source || !imgEl) return;

    const photos = Array.from(source.querySelectorAll('span')).map((el) => el.dataset.src);
    if (photos.length === 0) return;

    let currentIndex = 0;
    const render = () => {
        imgEl.src = photos[currentIndex];
        if (counterEl) counterEl.textContent = `${currentIndex + 1} / ${photos.length}`;
    };

    const openAt = (index) => {
        currentIndex = ((index % photos.length) + photos.length) % photos.length;
        render();
        lightbox.classList.add('open');
    };

    document.querySelectorAll('[data-open-lightbox]').forEach((el) => {
        el.addEventListener('click', () => {
            const idx = parseInt(el.dataset.openLightbox || '0', 10);
            openAt(Number.isNaN(idx) ? 0 : idx);
        });
    });

    if (closeBtn) closeBtn.addEventListener('click', () => lightbox.classList.remove('open'));
    if (prevBtn) prevBtn.addEventListener('click', () => openAt(currentIndex - 1));
    if (nextBtn) nextBtn.addEventListener('click', () => openAt(currentIndex + 1));

    document.addEventListener('keydown', (e) => {
        if (!lightbox.classList.contains('open')) return;
        if (e.key === 'Escape') lightbox.classList.remove('open');
        if (e.key === 'ArrowLeft') openAt(currentIndex - 1);
        if (e.key === 'ArrowRight') openAt(currentIndex + 1);
    });
}

/* --- Live Price Quote on Detail Page --- */
function initLiveBookingQuote() {
    const widget = document.querySelector('.booking-widget[data-homestay-id]');
    const checkInEl = document.getElementById('bwCheckIn');
    const checkOutEl = document.getElementById('bwCheckOut');
    if (!widget || !checkInEl || !checkOutEl) return;

    const homestayId = widget.dataset.homestayId;

    const refreshQuote = async () => {
        const ci = checkInEl.value;
        const co = checkOutEl.value;
        if (!ci || !co) return;

        try {
            const res = await fetch(`/api/homestay/${homestayId}/quote?checkIn=${encodeURIComponent(ci)}&checkOut=${encodeURIComponent(co)}`);
            if (!res.ok) return;
            const data = await res.json();
            if (data.error) {
                showToast(data.error);
                return;
            }
            document.getElementById('quoteNightLabel').textContent = `${data.nightlyFormatted} × ${data.nights} đêm`;
            document.getElementById('quoteBaseAmount').textContent = data.baseFormatted;
            document.getElementById('quoteCleaning').textContent = data.cleaningFormatted;
            document.getElementById('quoteService').textContent = data.serviceFormatted;
            document.getElementById('quoteTotal').textContent = data.totalFormatted;

            const discountRow = document.getElementById('quoteDiscountRow');
            const discountVal = document.getElementById('quoteDiscountAmount');
            if (discountRow && discountVal) {
                if (data.discountAmount > 0) {
                    discountRow.style.display = 'flex';
                    discountVal.textContent = `-${data.discountFormatted}`;
                } else {
                    discountRow.style.display = 'none';
                }
            }
        } catch (err) {
            console.error(err);
        }
    };

    checkInEl.addEventListener('change', refreshQuote);
    checkOutEl.addEventListener('change', refreshQuote);
}

/* --- Reusable Tabs (Trips & Host Center) --- */
function initTabs() {
    document.querySelectorAll('[data-tabs-container]').forEach((bar) => {
        const buttons = bar.querySelectorAll('.tab-btn[data-tab-target]');
        buttons.forEach((btn) => {
            btn.addEventListener('click', () => {
                const targetId = btn.dataset.tabTarget;
                buttons.forEach((b) => b.classList.remove('active'));
                btn.classList.add('active');

                const parent = bar.parentElement;
                if (!parent) return;
                parent.querySelectorAll(':scope > .tab-panel').forEach((panel) => {
                    panel.classList.toggle('active', panel.id === targetId);
                });
            });
        });
    });
}

/* --- Detail Share & Host Message --- */
function initDetailExtras() {
    const shareBtn = document.getElementById('shareListingBtn');
    if (shareBtn) {
        shareBtn.addEventListener('click', async () => {
            try {
                if (navigator.clipboard) {
                    await navigator.clipboard.writeText(window.location.href);
                }
                showToast('Đã sao chép liên kết chỗ ở!');
            } catch {
                showToast('Đã tạo liên kết chia sẻ chỗ ở!');
            }
        });
    }

    const sendMsgBtn = document.getElementById('sendHostMsgBtn');
    if (sendMsgBtn) {
        sendMsgBtn.addEventListener('click', () => {
            const input = document.getElementById('hostMsgInput');
            if (input && input.value.trim() === '') {
                showToast('Vui lòng nhập nội dung tin nhắn');
                return;
            }
            if (input) input.value = '';
            const modal = document.getElementById('messageHostModal');
            if (modal) modal.classList.remove('open');
            showToast('Đã gửi tin nhắn tới Chủ nhà!');
        });
    }
}

// +/- counters (e.g. adults/children in the booking widget); bounds come from the input's min/max
function initGuestSteppers() {
    document.querySelectorAll('[data-stepper]').forEach(stepper => {
        const input = stepper.querySelector('input');
        const minusBtn = stepper.querySelector('[data-step="-1"]');
        const plusBtn = stepper.querySelector('[data-step="1"]');
        if (!input || !minusBtn || !plusBtn) return;

        const min = parseInt(input.min, 10);
        const max = parseInt(input.max, 10);

        const render = () => {
            const value = parseInt(input.value, 10) || 0;
            minusBtn.disabled = value <= min;
            plusBtn.disabled = value >= max;
        };

        stepper.addEventListener('click', event => {
            const btn = event.target.closest('[data-step]');
            if (!btn || btn.disabled) return;
            const next = (parseInt(input.value, 10) || 0) + parseInt(btn.dataset.step, 10);
            input.value = Math.min(max, Math.max(min, next));
            render();
            input.dispatchEvent(new Event('change', { bubbles: true }));
        });

        render();
    });
}
