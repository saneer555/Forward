import { useState, useEffect } from 'react';
import { useParams, Link } from 'react-router-dom';
import axios from 'axios';
import { StatusBadge } from '../components/StatusBadge';
import { ArrowLeft, RefreshCw, CheckCircle2, Clock, AlertCircle } from 'lucide-react';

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
  const [doc, setDoc] = useState(null);
  const [loading, setLoading] = useState(true);

  const fetchDocument = async () => {
    try {
      const response = await axios.get(`/api/documents/${id}/status`);
      setDoc(response.data);
    } catch (error) {
      console.error('Failed to fetch document', error);
    } finally {
      setLoading(false);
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
                    <div className="relative flex items-center justify-center w-8 h-8 rounded-full bg-white border-2 z-10 
                      {isCompleted ? 'border-green-500 text-green-500' : isCurrent ? 'border-blue-500 text-blue-500' : isFailed ? 'border-red-500 text-red-500' : 'border-gray-300 text-gray-300'}">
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
                    </div>
                  </li>
                );
              })}
            </ul>
          </div>
        </div>
      </div>
    </div>
  );
};
