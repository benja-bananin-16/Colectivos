import React from 'react';

/** Mensaje de error bajo un campo de formulario. */
const FieldError = ({ msg }) => (
  msg ? <small className="field-error" role="alert">{msg}</small> : null
);

export default FieldError;
