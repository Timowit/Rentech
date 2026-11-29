// Interaksi kecil dasbor admin. Semua fitur tetap jalan tanpa file ini (formulir dan tautan biasa).
(function () {
  "use strict";

  // 1. Klik foto KTP, swafoto, atau bukti untuk memperbesar di dialog.
  var dialog = document.getElementById("pembesar");
  if (dialog && dialog.showModal) {
    var foto = document.getElementById("pembesar-foto");
    var judul = document.getElementById("pembesar-judul");
    document.addEventListener("click", function (e) {
      var tautan = e.target.closest("[data-perbesar]");
      if (tautan) {
        e.preventDefault();
        foto.src = tautan.getAttribute("href");
        foto.alt = tautan.getAttribute("data-perbesar");
        judul.textContent = tautan.getAttribute("data-perbesar");
        dialog.showModal();
        return;
      }
      if (e.target.closest("[data-tutup]") || e.target === dialog) dialog.close();
    });
  }

  // 2. Tombol "Tolak verifikasi" baru aktif setelah minimal satu alasan dipilih atau ditulis.
  document.querySelectorAll("[data-butuh-alasan]").forEach(function (tombol) {
    var form = tombol.form;
    function periksa() {
      var adaCentang = form.querySelector("input[name=alasan]:checked") !== null;
      var adaTeks = (form.querySelector("textarea[name=lainnya]") || {}).value;
      tombol.disabled = !(adaCentang || (adaTeks && adaTeks.trim()));
    }
    form.addEventListener("input", periksa);
    periksa();
  });

  // 3. Cegah klik ganda: tombol kirim dimatikan setelah formulir dikirim.
  document.addEventListener("submit", function (e) {
    var tombol = e.target.querySelector("button[type=submit]");
    if (tombol) setTimeout(function () { tombol.disabled = true; }, 0);
  });

  // 4. Percakapan Hubungi tim: ambil pesan baru tiap 5 detik selama tab terlihat.
  var kotak = document.getElementById("pesan");
  if (kotak) {
    var keBawah = function () { kotak.scrollTop = kotak.scrollHeight; };
    keBawah();
    var muat = function () {
      if (document.hidden) return;
      var diBawah = kotak.scrollHeight - kotak.scrollTop - kotak.clientHeight < 40;
      fetch(kotak.getAttribute("data-muat"), { credentials: "same-origin" })
        .then(function (r) { if (!r.ok) throw r; return r.text(); })
        .then(function (html) {
          // Server sudah meng-escape teks pengguna di potongan ini.
          var baru = new DOMParser().parseFromString(html, "text/html").body.firstElementChild;
          if (baru && baru.innerHTML !== kotak.innerHTML) {
            kotak.innerHTML = baru.innerHTML;
            if (diBawah) keBawah();
          }
        })
        .catch(function () { /* coba lagi di putaran berikutnya */ });
    };
    setInterval(muat, 5000);

    // Enter mengirim, Shift+Enter baris baru.
    var teks = document.getElementById("teks");
    if (teks) {
      teks.addEventListener("keydown", function (e) {
        if (e.key === "Enter" && !e.shiftKey && teks.value.trim()) {
          e.preventDefault();
          teks.form.requestSubmit();
        }
      });
    }
  }
})();
