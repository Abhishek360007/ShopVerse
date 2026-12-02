import axios from "axios";
import { API_BASE_URL, getHeaders } from "./constant";
import { errorMessage } from "../utils/format";

let checkoutScript;

export function loadRazorpay() {
  if (window.Razorpay) return Promise.resolve(window.Razorpay);
  if (!checkoutScript) {
    checkoutScript = new Promise((resolve, reject) => {
      const script = document.createElement("script");
      script.src = "https://checkout.razorpay.com/v1/checkout.js";
      const fail = () => {
        script.remove();
        checkoutScript = undefined;
        reject(new Error("Razorpay Checkout could not load. Please try again."));
      };
      script.onload = () => window.Razorpay ? resolve(window.Razorpay) : fail();
      script.onerror = fail;
      document.head.appendChild(script);
    });
  }
  return checkoutScript;
}

export async function razorpayAvailable() {
  const response = await axios.get(`${API_BASE_URL}/api/order/razorpay`, { headers: getHeaders() });
  return response.data?.enabled === true;
}

export async function confirmRazorpayPayment(orderId, payment) {
  try {
    await axios.post(`${API_BASE_URL}/api/order/${orderId}/razorpay`, {
      paymentId: payment.razorpay_payment_id,
      signature: payment.razorpay_signature,
    }, { headers: getHeaders() });
  } catch (error) {
    throw new Error(errorMessage(error, "Could not verify the Razorpay payment. Please try again."));
  }
}
