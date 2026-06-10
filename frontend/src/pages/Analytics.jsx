import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import axios from 'axios';
import { BarChart3, AlertTriangle } from 'lucide-react';

export const Analytics = () => {
  const navigate = useNavigate();
  const [summary, setSummary] = useState(null);
  const [dailyData, setDailyData] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    const fetchAnalytics = async () => {
      try {
        const [summaryRes, dailyRes] = await Promise.all([
          axios.get('/api/analytics/summary'),
          axios.get('/api/analytics/daily')
        ]);

        setSummary(summaryRes.data);
        setDailyData(dailyRes.data);
        setError('');
      } catch (err) {
        console.error('Failed to fetch analytics', err);
        if (err.response?.status === 401 || err.response?.status === 403) {
          navigate('/login');
          return;
        }
        setError('Failed to load analytics');
      } finally {
        setLoading(false);
      }
    };

    fetchAnalytics();
  }, [navigate]);

  if (loading) {
    return <div className="p-8 text-center">Loading analytics...</div>;
  }

  if (error) {
    return <div className="p-8 text-center text-red-600">{error}</div>;
  }

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
      <div className="mb-8">
        <h1 className="text-3xl font-bold text-gray-900 flex items-center">
          <BarChart3 className="w-8 h-8 mr-3 text-blue-600" />
          Analytics Dashboard
        </h1>
        <p className="text-gray-600 mt-2">Track your document processing metrics</p>
      </div>

      {/* Summary Cards */}
      <div className="grid grid-cols-1 md:grid-cols-3 gap-6 mb-8">
        <div className="bg-white rounded-lg shadow p-6">
          <p className="text-gray-500 text-sm font-medium">Documents Processed</p>
          <p className="text-3xl font-bold text-gray-900 mt-2">{summary?.totalProcessed || 0}</p>
          <p className="text-gray-600 text-xs mt-2">This month</p>
        </div>

        <div className="bg-white rounded-lg shadow p-6">
          <p className="text-gray-500 text-sm font-medium">Monthly Limit</p>
          <p className="text-3xl font-bold text-gray-900 mt-2">
            {summary?.tierLimit === -1 ? 'Unlimited' : summary?.tierLimit || 0}
          </p>
          <p className="text-gray-600 text-xs mt-2">Your tier limit</p>
        </div>

        <div className={`rounded-lg shadow p-6 ${summary?.tierLimitWarning ? 'bg-yellow-50' : 'bg-white'}`}>
          <p className="text-gray-500 text-sm font-medium flex items-center">
            {summary?.tierLimitWarning && <AlertTriangle className="w-4 h-4 mr-2 text-yellow-600" />}
            Usage Status
          </p>
          <p className={`text-3xl font-bold mt-2 ${summary?.tierLimitWarning ? 'text-yellow-600' : 'text-green-600'}`}>
            {summary?.tierLimit === -1 ? 'Healthy' : summary?.tierLimitWarning ? '⚠ Near Limit' : 'Healthy'}
          </p>
          <p className="text-gray-600 text-xs mt-2">
            {summary?.tierLimitWarning && 'Consider upgrading your plan'}
            {!summary?.tierLimitWarning && 'You have plenty of quota left'}
          </p>
        </div>
      </div>

      {/* Daily Activity */}
      <div className="bg-white rounded-lg shadow">
        <div className="px-6 py-4 border-b border-gray-200">
          <h2 className="text-lg font-semibold text-gray-900">Daily Activity</h2>
        </div>
        <div className="overflow-x-auto">
          <table className="w-full">
            <thead>
              <tr className="bg-gray-50 border-b border-gray-200">
                <th className="px-6 py-3 text-left text-sm font-medium text-gray-700">Date</th>
                <th className="px-6 py-3 text-left text-sm font-medium text-gray-700">Processed</th>
                <th className="px-6 py-3 text-left text-sm font-medium text-gray-700">Failed</th>
                <th className="px-6 py-3 text-left text-sm font-medium text-gray-700">Needs Review</th>
                <th className="px-6 py-3 text-left text-sm font-medium text-gray-700">Avg Confidence</th>
              </tr>
            </thead>
            <tbody>
              {dailyData.length === 0 ? (
                <tr>
                  <td colSpan="5" className="px-6 py-8 text-center text-gray-500">
                    No analytics data available yet
                  </td>
                </tr>
              ) : (
                dailyData.map((day, idx) => (
                  <tr key={idx} className="border-b border-gray-200 hover:bg-gray-50">
                    <td className="px-6 py-4 text-sm text-gray-900">{day.date}</td>
                    <td className="px-6 py-4 text-sm">
                      <span className="inline-flex items-center px-3 py-1 rounded-full text-sm font-medium bg-green-100 text-green-800">
                        {day.documentsProcessed || 0}
                      </span>
                    </td>
                    <td className="px-6 py-4 text-sm">
                      <span className="inline-flex items-center px-3 py-1 rounded-full text-sm font-medium bg-red-100 text-red-800">
                        {day.documentsFailed || 0}
                      </span>
                    </td>
                    <td className="px-6 py-4 text-sm">
                      <span className="inline-flex items-center px-3 py-1 rounded-full text-sm font-medium bg-yellow-100 text-yellow-800">
                        {day.documentsNeedsReview || 0}
                      </span>
                    </td>
                    <td className="px-6 py-4 text-sm text-gray-900">
                      {day.avgConfidenceScore ? (day.avgConfidenceScore * 100).toFixed(1) + '%' : 'N/A'}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};

