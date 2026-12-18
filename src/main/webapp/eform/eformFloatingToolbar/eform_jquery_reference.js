/*
 * Keeps OpenO's jQuery, loaded with are-you-sure and jQuery UI, so the
 * toolbar can put it back if an eForm script removes or replaces it.
 */
window.openoJQuery = window.jQuery;

/*
 * eForms that load their own jQuery call noConflict to hand $ and jQuery
 * back to OpenO's jQuery. Their jQuery tag is removed on the server, so
 * keep $ and jQuery as they are.
 */
window.openoJQuery.noConflict = function () {
	return window.openoJQuery;
};

/*
 * .size() was removed in jQuery 3; older eForms and their scripts still call it.
 */
window.openoJQuery.fn.size = function () {
	return this.length;
};
