import clsx from 'clsx';

export const StatusBadge = ({ status }) => {
  const getStatusColor = (s) => {
    switch (s) {
      case 'UPLOADED':
        return 'bg-blue-100 text-blue-800';
      case 'PROCESSING':
      case 'OCR':
      case 'EXTRACTION':
      case 'TEMPLATE_MATCHING':
      case 'DOCUMENT_GENERATION':
        return 'bg-yellow-100 text-yellow-800';
      case 'NEEDS_REVIEW':
        return 'bg-orange-100 text-orange-800';
      case 'COMPLETED':
        return 'bg-green-100 text-green-800';
      case 'FAILED':
        return 'bg-red-100 text-red-800';
      default:
        return 'bg-gray-100 text-gray-800';
    }
  };

  return (
    <span
      className={clsx(
        'px-2 inline-flex text-xs leading-5 font-semibold rounded-full',
        getStatusColor(status)
      )}
    >
      {status}
    </span>
  );
};
