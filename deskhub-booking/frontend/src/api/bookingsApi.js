async function parseResponse(res) {
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.error || `Request failed (${res.status})`);
  }
  return data;
}

export async function fetchHealth() {
  return parseResponse(await fetch("/api/health"));
}

export async function fetchZones() {
  return parseResponse(await fetch("/api/zones"));
}

export async function fetchBookings({ status = "", q = "", zoneType = "" } = {}) {
  const params = new URLSearchParams();
  if (status) params.set("status", status);
  if (q) params.set("q", q);
  if (zoneType) params.set("zoneType", zoneType);
  const query = params.toString();
  return parseResponse(await fetch(`/api/bookings${query ? `?${query}` : ""}`));
}

export async function checkInBooking(id) {
  return parseResponse(
    await fetch(`/api/bookings/${id}/check-in`, {
      method: "POST",
    })
  );
}

export async function extendBooking(id, extraDays) {
  return parseResponse(
    await fetch(`/api/bookings/${id}/extend`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ extraDays }),
    })
  );
}

export async function fetchExtensionHistory(id) {
  return parseResponse(await fetch(`/api/bookings/${id}/extensions`));
}

export async function checkOutBooking(id, cardReturned) {
  return parseResponse(
    await fetch(`/api/bookings/${id}/check-out`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ cardReturned }),
    })
  );
}

export async function fetchMonthlyReport(month) {
  const params = new URLSearchParams();
  if (month) params.set("month", month);
  return parseResponse(await fetch(`/api/reports/monthly?${params.toString()}`));
}

export async function createBooking(payload) {
  return parseResponse(
    await fetch("/api/bookings", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload),
    })
  );
}
