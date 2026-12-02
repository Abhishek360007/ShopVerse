import { useState } from 'react';
import { Link } from 'react-router-dom';
import { formatPrice } from '../../utils/format';

const amount = 2499;

export default function RazorpayDemo() {
  const [status, setStatus] = useState('ready');

  return (
    <div className="shell py-8">
      <h1 className="text-3xl font-extrabold tracking-tight">Razorpay checkout demo</h1>
      <p className="mt-2 text-sm text-muted">Simulated payment using a sample cart. No payment details are required.</p>

      <div className="mt-6 grid gap-6 lg:grid-cols-[1fr_360px]">
        <section className="card rounded-2xl p-6">
          <h2 className="text-lg font-extrabold">Payment method</h2>
          <div className="mt-4 rounded-2xl border border-brand-purple bg-brand-purple/10 p-4">
            <p className="font-bold">Razorpay</p>
            <p className="mt-1 text-sm text-muted">Simulation</p>
          </div>
          {status === 'ready' && (
            <button type="button" className="btn-primary mt-6" onClick={() => setStatus('open')}>
              Pay with Razorpay · {formatPrice(amount)}
            </button>
          )}
          {status === 'open' && (
            <div className="mt-6" role="group" aria-label="Simulated checkout">
              <p className="font-semibold">Simulated Razorpay checkout</p>
              <div className="mt-4 flex flex-wrap items-center gap-4">
                <button type="button" className="btn-primary" onClick={() => setStatus('success')}>Simulate successful payment</button>
                <button type="button" className="text-sm text-muted hover:text-fg" onClick={() => setStatus('ready')}>Cancel</button>
              </div>
            </div>
          )}
          {status === 'success' && (
            <div className="mt-6">
              <p role="status" className="font-semibold text-emerald-400">Demo payment successful. No charge or order was created.</p>
              <button type="button" className="mt-4 text-sm text-brand-pink hover:underline" onClick={() => setStatus('ready')}>Restart demo</button>
            </div>
          )}
        </section>

        <aside className="card h-fit rounded-2xl p-6">
          <h2 className="text-lg font-extrabold">Order summary</h2>
          <div className="mt-4 flex items-center gap-3 text-sm">
            <img src="/images/products/velocity-pro-running-shoes.jpg" alt="" className="h-12 w-14 rounded-lg object-cover" />
            <span>Velocity Pro Running Shoes</span>
          </div>
          <p className="mt-4 flex justify-between border-t border-line pt-4 font-bold"><span>Total</span><span>{formatPrice(amount)}</span></p>
        </aside>
      </div>
      <Link to="/" className="mt-6 inline-block text-sm text-muted hover:text-fg">Back to ShopVerse</Link>
    </div>
  );
}
