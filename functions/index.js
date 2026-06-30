const { onRequest } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const crypto = require("crypto");

initializeApp();
const db = getFirestore();

const shopifyWebhookSecret = defineSecret("SHOPIFY_WEBHOOK_SECRET");

// Called by the Android app (WebAppInterface -> PushBackendClient) once a logged-in
// customer's page loads, so order-status pushes can be targeted to their device(s).
exports.registerDevice = onRequest({ cors: true }, async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).send("Method not allowed");
    return;
  }

  const { customerId, email, fcmToken } = req.body || {};
  if (!customerId || !fcmToken) {
    res.status(400).send("customerId and fcmToken are required");
    return;
  }

  await db
    .collection("device_tokens")
    .doc(String(customerId))
    .set(
      {
        email: email || null,
        tokens: FieldValue.arrayUnion(fcmToken),
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

  res.status(204).send();
});

// Shopify webhook target for orders/create and orders/fulfilled
// (Settings -> Notifications -> Webhooks in the Shopify admin — see README).
exports.shopifyOrderWebhook = onRequest({ secrets: [shopifyWebhookSecret] }, async (req, res) => {
  const hmacHeader = req.get("X-Shopify-Hmac-Sha256");
  const digest = crypto
    .createHmac("sha256", shopifyWebhookSecret.value())
    .update(req.rawBody)
    .digest("base64");

  if (!hmacHeader || digest !== hmacHeader) {
    res.status(401).send("Invalid webhook signature");
    return;
  }

  const topic = req.get("X-Shopify-Topic") || "";
  const order = JSON.parse(req.rawBody.toString("utf8"));
  const customerId = order.customer && order.customer.id;
  if (!customerId) {
    res.status(200).send("No customer on order, ignoring");
    return;
  }

  const { title, body } = messageFor(topic, order);
  if (!title) {
    res.status(200).send(`Ignoring topic ${topic}`);
    return;
  }

  const tokenDoc = await db.collection("device_tokens").doc(String(customerId)).get();
  const tokens = tokenDoc.exists ? tokenDoc.data().tokens || [] : [];
  if (tokens.length === 0) {
    res.status(200).send("No registered devices for customer");
    return;
  }

  await getMessaging().sendEachForMulticast({
    tokens,
    notification: { title, body },
    data: { deep_link: `https://bongtrendz.in/account/orders/${order.id}` },
  });

  res.status(200).send("Notified");
});

function messageFor(topic, order) {
  const orderName = order.name || `#${order.order_number}`;
  if (topic === "orders/create") {
    return { title: "Order confirmed", body: `Your order ${orderName} has been placed.` };
  }
  if (
    topic === "orders/fulfilled" ||
    (topic === "orders/updated" && order.fulfillment_status === "fulfilled")
  ) {
    return { title: "Order shipped", body: `Your order ${orderName} is on its way.` };
  }
  return { title: null, body: null };
}
