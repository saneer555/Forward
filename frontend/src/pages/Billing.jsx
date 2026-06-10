import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import axios from 'axios';
import { CreditCard, Check, AlertCircle } from 'lucide-react';

const PLANS = [
  {
    name: 'Starter',
    priceId: 'price_starter',
    price: '$29',
    documents: '100/month',
    features: [
      'Up to 100 documents per month',
      'Basic OCR (GPT-4o Vision)',
      'Email support',
      'Watermarked PDFs',
      '7-day share link expiry'
    ],
    cta: 'Current Plan'
  },
  {
    name: 'Growth',
    priceId: 'price_growth',
    price: '$99',
    documents: '1,000/month',
    features: [
      'Up to 1,000 documents per month',
      'Advanced OCR with native PDF support',
      'Template customization',
      'Priority support',
      'Unlimited share link expiry',
      'Monthly analytics'
    ],
    cta: 'Upgrade to Growth',
    recommended: true
  },
  {
    name: 'Enterprise',
    priceId: 'price_enterprise',
    price: 'Custom',
    documents: 'Unlimited',
    features: [
      'Unlimited documents',
      'Full API access',
      'Dedicated support',
      'Custom integrations',
      'SLA guarantees',
      'Advanced analytics & reporting'
    ],
    cta: 'Contact Sales'
  }
];

export const Billing = () => {
  const navigate = useNavigate();
  const [currentPlan, setCurrentPlan] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [processing, setProcessing] = useState(null);

  useEffect(() => {
    const fetchBillingInfo = async () => {
      try {
        const response = await axios.get('/api/billing/current-plan');
        setCurrentPlan(response.data.tier);
        setError('');
      } catch (err) {
        console.error('Failed to fetch billing info', err);
        if (err.response?.status === 401) {
          navigate('/login');
          return;
        }
        setError('Failed to load billing information');
      } finally {
        setLoading(false);
      }
    };

    fetchBillingInfo();
  }, [navigate]);

  const handleUpgrade = async (priceId) => {
    if (priceId === 'price_enterprise') {
      window.location.href = 'mailto:sales@forwardos.com?subject=Enterprise%20Plan%20Inquiry';
      return;
    }

    try {
      setProcessing(priceId);
      const response = await axios.post('/api/billing/create-checkout-session', {
        priceId
      });
      window.location.href = response.data.url;
    } catch (err) {
      setError('Failed to create checkout session');
      setProcessing(null);
    }
  };

  if (loading) {
    return <div className="p-8 text-center">Loading billing information...</div>;
  }

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
      <div className="mb-8">
        <h1 className="text-3xl font-bold text-gray-900 flex items-center">
          <CreditCard className="w-8 h-8 mr-3 text-blue-600" />
          Billing & Plans
        </h1>
        <p className="text-gray-600 mt-2">Choose the perfect plan for your document processing needs</p>
      </div>

      {error && (
        <div className="mb-6 bg-red-50 border border-red-200 text-red-700 px-4 py-3 rounded flex items-center">
          <AlertCircle className="w-5 h-5 mr-2" />
          {error}
        </div>
      )}

      <div className="grid grid-cols-1 md:grid-cols-3 gap-8 mb-8">
        {PLANS.map((plan) => (
          <div
            key={plan.priceId}
            className={`relative rounded-lg shadow-lg overflow-hidden transition-transform hover:scale-105 ${
              plan.recommended ? 'ring-2 ring-blue-600 md:scale-105' : ''
            }`}
          >
            {plan.recommended && (
              <div className="bg-blue-600 text-white px-4 py-1 text-sm font-medium text-center">
                RECOMMENDED
              </div>
            )}

            <div className={`p-8 ${plan.recommended ? 'bg-blue-50' : 'bg-white'}`}>
              <h3 className="text-2xl font-bold text-gray-900">{plan.name}</h3>
              <p className="text-4xl font-bold text-gray-900 mt-2">{plan.price}</p>
              <p className="text-sm text-gray-600 mt-1">per month</p>

              <p className="text-lg font-semibold text-gray-700 mt-4">{plan.documents}</p>
              <p className="text-sm text-gray-600">documents</p>

              <button
                onClick={() => handleUpgrade(plan.priceId)}
                disabled={processing === plan.priceId}
                className={`w-full mt-6 py-3 px-4 rounded-md font-medium transition-colors ${
                  currentPlan === plan.name.toUpperCase()
                    ? 'bg-gray-200 text-gray-600 cursor-default'
                    : plan.recommended
                    ? 'bg-blue-600 text-white hover:bg-blue-700'
                    : 'bg-gray-100 text-gray-900 hover:bg-gray-200'
                }`}
              >
                {processing === plan.priceId ? 'Processing...' : plan.cta}
              </button>

              <ul className="mt-6 space-y-4">
                {plan.features.map((feature, idx) => (
                  <li key={idx} className="flex items-start">
                    <Check className="w-5 h-5 text-green-500 mr-3 flex-shrink-0 mt-0.5" />
                    <span className="text-sm text-gray-700">{feature}</span>
                  </li>
                ))}
              </ul>
            </div>
          </div>
        ))}
      </div>

      {/* Comparison Table */}
      <div className="bg-white rounded-lg shadow-lg overflow-hidden">
        <div className="px-6 py-4 bg-gray-50 border-b border-gray-200">
          <h2 className="text-lg font-semibold text-gray-900">Feature Comparison</h2>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full">
            <thead>
              <tr className="bg-gray-50 border-b border-gray-200">
                <th className="px-6 py-3 text-left text-sm font-medium text-gray-700">Feature</th>
                <th className="px-6 py-3 text-center text-sm font-medium text-gray-700">Starter</th>
                <th className="px-6 py-3 text-center text-sm font-medium text-gray-700">Growth</th>
                <th className="px-6 py-3 text-center text-sm font-medium text-gray-700">Enterprise</th>
              </tr>
            </thead>
            <tbody>
              <tr className="border-b border-gray-200">
                <td className="px-6 py-4 text-sm font-medium text-gray-900">Monthly Documents</td>
                <td className="px-6 py-4 text-center text-sm text-gray-600">100</td>
                <td className="px-6 py-4 text-center text-sm text-gray-600">1,000</td>
                <td className="px-6 py-4 text-center text-sm text-gray-600">Unlimited</td>
              </tr>
              <tr className="border-b border-gray-200">
                <td className="px-6 py-4 text-sm font-medium text-gray-900">OCR Model</td>
                <td className="px-6 py-4 text-center text-sm text-gray-600">GPT-4o Vision</td>
                <td className="px-6 py-4 text-center text-sm text-gray-600">Google Doc AI + GPT-4o</td>
                <td className="px-6 py-4 text-center text-sm text-gray-600">Custom</td>
              </tr>
              <tr className="border-b border-gray-200">
                <td className="px-6 py-4 text-sm font-medium text-gray-900">Template Customization</td>
                <td className="px-6 py-4 text-center"><span className="text-gray-400">—</span></td>
                <td className="px-6 py-4 text-center"><Check className="w-5 h-5 text-green-500 inline" /></td>
                <td className="px-6 py-4 text-center"><Check className="w-5 h-5 text-green-500 inline" /></td>
              </tr>
              <tr className="border-b border-gray-200">
                <td className="px-6 py-4 text-sm font-medium text-gray-900">API Access</td>
                <td className="px-6 py-4 text-center"><span className="text-gray-400">—</span></td>
                <td className="px-6 py-4 text-center"><Check className="w-5 h-5 text-green-500 inline" /></td>
                <td className="px-6 py-4 text-center"><Check className="w-5 h-5 text-green-500 inline" /></td>
              </tr>
              <tr className="border-b border-gray-200">
                <td className="px-6 py-4 text-sm font-medium text-gray-900">Priority Support</td>
                <td className="px-6 py-4 text-center"><span className="text-gray-400">—</span></td>
                <td className="px-6 py-4 text-center"><Check className="w-5 h-5 text-green-500 inline" /></td>
                <td className="px-6 py-4 text-center"><Check className="w-5 h-5 text-green-500 inline" /></td>
              </tr>
              <tr>
                <td className="px-6 py-4 text-sm font-medium text-gray-900">SLA Guarantee</td>
                <td className="px-6 py-4 text-center"><span className="text-gray-400">—</span></td>
                <td className="px-6 py-4 text-center"><span className="text-gray-400">—</span></td>
                <td className="px-6 py-4 text-center"><Check className="w-5 h-5 text-green-500 inline" /></td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};

