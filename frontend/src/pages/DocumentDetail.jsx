import { useState, useEffect } from 'react';
import { useParams, Link, useNavigate } from 'react-router-dom';
import axios from 'axios';
import { StatusBadge } from '../components/StatusBadge';
import { ArrowLeft, RefreshCw, CheckCircle2, Clock, AlertCircle, Download } from 'lucide-react';

const STEPS = [
  'UPLOADED',
  'OCR',
  'EXTRACTION',
  'TEMPLATE_MATCHING',
  'DOCUMENT_GENERATION',
  'COMPLETED',
];

export const DocumentDetail = () => {
  const { id } = useParams();
  const navigate = useNavigate();
  const [doc, setDoc] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [downloading, setDownloading] = useState(false);

  const fetchDocument = async () => {
    try {
      const response = await axios.get(`/api/documents/${id}/status`);
      setDoc(response.data);
      setError('');
    } catch (error) {
      console.error('Failed to fetch document', error);
      if (error.response?.status === 401 || error.response?.status === 403) {
        navigate('/login');
        return;
      }
      setError('Failed to fetch document status');
    } finally {
      setLoading(false);
    }
  };

  const handleDownload = async () => {
    try {
      setDownloading(true);
      const response = await axios.get(`/api/documents/${id}/download`);
      // Create download link
      const link = document.createElement('a');
      link.href = response.data.url;
      link.download = response.data.filename;
      document.body.appendChild(link);
      link.click();
      document.body.removeChild(link);
    } catch (error) {
      console.error('Download failed', error);
      setError('Failed to download document');
    } finally {
      setDownloading(false);
    }
  };

  useEffect(() => {
    fetchDocument();
    
    let interval;
    // Continue polling until COMPLETED or FAILED
    if (doc?.status !== 'COMPLETED' && doc?.status !== 'FAILED') {
      interval = setInterval(fetchDocument, 3000);
    }
    
    return () => clearInterval(interval);
  }, [id, doc?.status]);

  if (loading && !doc) {
    return <div className="p-8 text-center">Loading...</div>;
  }

  if (error && !doc) {
    return <div className="p-8 text-center text-red-600">{error}</div>;
  }

  if (!doc) {
    return <div className="p-8 text-center text-red-600">Document not found</div>;
  }

  const currentStepIndex = STEPS.indexOf(doc.currentStep);

  return (
    <div className="max-w-5xl mx-auto px-4 py-8">
      <div className="mb-6">
        <Link to="/dashboard" className="inline-flex items-center text-sm text-gray-500 hover:text-gray-700">
          <ArrowLeft className="w-4 h-4 mr-1" />
          Back to Dashboard
        </Link>
      </div>

      {error && (
        <div className="mb-4 bg-red-50 border border-red-200 text-red-700 px-4 py-3 rounded">
          {error}
        </div>
      )}

      <div className="bg-white shadow overflow-hidden sm:rounded-lg">
        <div className="px-4 py-5 sm:px-6 flex justify-between items-center">
          <div>
            <h3 className="text-lg leading-6 font-medium text-gray-900">
              Document Processing Status
            </h3>
            <p className="mt-1 max-w-2xl text-sm text-gray-500">
              ID: {id}
            </p>
          </div>
          <div className="flex items-center space-x-4">
            {doc.status === 'PROCESSING' && (
              <RefreshCw className="w-5 h-5 text-blue-500 animate-spin" />
            )}
            <StatusBadge status={doc.status} />
            {doc.status === 'COMPLETED' && doc.generatedFileUrl && (
              <button
                onClick={handleDownload}
                disabled={downloading}
                className="inline-flex items-center px-3 py-2 border border-transparent text-sm leading-4 font-medium rounded-md text-white bg-blue-600 hover:bg-blue-700 disabled:bg-blue-400"
              >
                <Download className="w-4 h-4 mr-2" />
                {downloading ? 'Downloading...' : 'Download'}
              </button>
            )}
          </div>
        </div>

        <div className="border-t border-gray-200 px-4 py-5 sm:p-6">
          <div className="relative">
            {/* Vertical Line */}
            <div className="absolute top-0 left-4 h-full w-0.5 bg-gray-200"></div>

            <ul className="space-y-6 relative">
              {STEPS.map((step, index) => {
                const isCompleted = index < currentStepIndex || doc.status === 'COMPLETED';
                const isCurrent = index === currentStepIndex && doc.status !== 'COMPLETED' && doc.status !== 'FAILED';
                const isFailed = doc.status === 'FAILED' && index === currentStepIndex;

                return (
                  <li key={step} className="flex items-start">
                    <div className={`relative flex items-center justify-center w-8 h-8 rounded-full bg-white border-2 z-10 ${
                      isCompleted ? 'border-green-500 text-green-500' : 
                      isCurrent ? 'border-blue-500 text-blue-500' : 
                      isFailed ? 'border-red-500 text-red-500' : 
                      'border-gray-300 text-gray-300'
                    }`}>
                      {isCompleted ? (
                        <CheckCircle2 className="w-5 h-5 text-green-500" />
                      ) : isCurrent ? (
                        <Clock className="w-5 h-5 text-blue-500" />
                      ) : isFailed ? (
                        <AlertCircle className="w-5 h-5 text-red-500" />
                      ) : (
                        <div className="w-3 h-3 rounded-full bg-gray-300"></div>
                      )}
                    </div>
                    <div className="ml-4 mt-1">
                      <p className={`text-sm font-medium ${
                        isCompleted || isCurrent ? 'text-gray-900' : 'text-gray-500'
                      }`}>
                        {step.replace('_', ' ')}
                      </p>
                      {isFailed && doc.errorMessage && (
                        <p className="mt-1 text-sm text-red-600">
                          {doc.errorMessage}
                        </p>
                      )}
                      {doc.retryCount > 0 && (
                        <p className="mt-1 text-xs text-gray-500">
                          Retry attempts: {doc.retryCount}
                        </p>
                      )}
                    </div>
                  </li>
                );
              })}
            </ul>
          </div>
        </div>

        {doc.confidenceScore && (
          <div className="border-t border-gray-200 px-4 py-5 sm:p-6">
            <h4 className="text-sm font-medium text-gray-900 mb-4">Extraction Confidence</h4>
            <div className="flex items-center">
              <div className="flex-1 bg-gray-200 rounded-full h-2 mr-4">
                <div
                  className={`h-2 rounded-full ${
                    doc.confidenceScore >= 80 ? 'bg-green-500' :
                    doc.confidenceScore >= 60 ? 'bg-yellow-500' :
                    'bg-red-500'
                  }`}
                  style={{ width: `${doc.confidenceScore}%` }}
                ></div>
              </div>
              <span className="text-sm font-medium">{doc.confidenceScore.toFixed(1)}%</span>
            </div>
          </div>
        )}
      </div>
    </div>
  );
};
