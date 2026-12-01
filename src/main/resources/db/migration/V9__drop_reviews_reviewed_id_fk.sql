-- Permite que reviewed_id armazene serviceId (ou storeId/userId) sem violar FK de users(id)
ALTER TABLE reviews
    DROP CONSTRAINT IF EXISTS reviews_reviewed_id_fkey;
