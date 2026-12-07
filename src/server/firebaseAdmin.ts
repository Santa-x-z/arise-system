
import {
  cert,
  getApps,
  initializeApp,
} from 'firebase-admin/app';

import { getFirestore } from 'firebase-admin/firestore';

export function getFirebaseDb() {
  const encodedCredentials =
    process.env.FIREBASE_SERVICE_ACCOUNT_BASE64?.trim();

  if (!encodedCredentials) {
    throw new Error(
      'FIREBASE_SERVICE_ACCOUNT_BASE64 is not configured.'
    );
  }

  let app = getApps()[0];

  if (!app) {
    const serviceAccount = JSON.parse(
      Buffer.from(encodedCredentials, 'base64').toString('utf8')
    );

    app = initializeApp({
      credential: cert(serviceAccount),
    });
  }

  return getFirestore(app);
}
