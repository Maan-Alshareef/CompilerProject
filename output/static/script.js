document.addEventListener("submit", function (event) {
    const form = event.target;
    if (form.matches("[data-confirm-delete]") && !window.confirm("Delete this product?")) {
        event.preventDefault();
    }
});
