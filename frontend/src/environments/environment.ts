// Le front passe UNIQUEMENT par l'API Gateway (Spring Cloud Gateway, port 8090) :
// la gateway vérifie le jeton JWT puis route vers auth / sales / purchase / inventory / analytics.
export const environment = {
  production: false,
  apiUrl: 'http://localhost:8090/api/v1',
  company: {
    name: 'MiniERP Cloud',
    address: 'Sfax, Tunisie',
    nif: '1234567A/M/A/000',
    rc: '-',
    capital: '-',
    phone: '-',
    email: 'contact@minierp.tn',
  },
};
