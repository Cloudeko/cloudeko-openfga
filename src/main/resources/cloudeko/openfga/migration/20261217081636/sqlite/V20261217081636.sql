CREATE TABLE "openfga_store" ("id" TEXT NOT NULL, "name" TEXT NOT NULL, "created_at" TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%f', 'now') || '000Z'), "updated_at" TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%f', 'now') || '000Z'), "deleted_at" TEXT, CONSTRAINT "pk_openfga_store" PRIMARY KEY ("id"));

CREATE TABLE "openfga_authorization_model" ("store" TEXT NOT NULL, "authorization_model_id" TEXT NOT NULL, "schema_version" TEXT NOT NULL, "serialized_protobuf" BLOB NOT NULL, CONSTRAINT "pk_openfga_authorization_model" PRIMARY KEY ("store", "authorization_model_id"));

CREATE TABLE "openfga_tuple" ("id" INTEGER NOT NULL, "store" TEXT NOT NULL, "object_type" TEXT NOT NULL, "object_id" TEXT NOT NULL, "relation" TEXT NOT NULL, "_user" TEXT NOT NULL, "user_type" TEXT NOT NULL, "condition_name" TEXT, "condition_context" BLOB, "inserted_at" TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%f', 'now') || '000Z'), CONSTRAINT "pk_openfga_tuple" PRIMARY KEY ("id"));

CREATE UNIQUE INDEX "ux_openfga_tuple_key" ON "openfga_tuple" ("store", "object_type", "object_id", "relation", "_user");

CREATE INDEX "ix_openfga_tuple_user_lookup" ON "openfga_tuple" ("store", "_user", "relation", "object_type", "object_id");

CREATE TABLE "openfga_changelog" ("id" INTEGER NOT NULL, "store" TEXT NOT NULL, "object_type" TEXT NOT NULL, "object_id" TEXT NOT NULL, "relation" TEXT NOT NULL, "_user" TEXT NOT NULL, "condition_name" TEXT, "condition_context" BLOB, "operation" INTEGER NOT NULL, "inserted_at" TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%f', 'now') || '000Z'), CONSTRAINT "pk_openfga_changelog" PRIMARY KEY ("id"));

CREATE INDEX "ix_openfga_changelog_store" ON "openfga_changelog" ("store", "id");

CREATE TABLE "openfga_assertion" ("store" TEXT NOT NULL, "authorization_model_id" TEXT NOT NULL, "assertions" BLOB NOT NULL, CONSTRAINT "pk_openfga_assertion" PRIMARY KEY ("store", "authorization_model_id"));

CREATE TRIGGER "tg_openfga_store_update" AFTER UPDATE ON "openfga_store" BEGIN
  UPDATE "openfga_store" SET "updated_at" = (strftime('%Y-%m-%dT%H:%M:%f', 'now') || '000Z') WHERE "openfga_store"."id" = NEW."id";
END;

CREATE TRIGGER "tg_openfga_authorization_model_update" AFTER UPDATE ON "openfga_authorization_model" BEGIN
  SELECT RAISE(ABORT, 'An authorization model never changes.') FROM "openfga_authorization_model" WHERE "openfga_authorization_model"."store" = NEW."store" AND "openfga_authorization_model"."authorization_model_id" = NEW."authorization_model_id" AND (NOT 0);
END;

CREATE TRIGGER "tg_openfga_tuple_insert" AFTER INSERT ON "openfga_tuple" BEGIN
  INSERT INTO "openfga_changelog" ("store", "object_type", "object_id", "relation", "_user", "condition_name", "condition_context", "operation") SELECT "openfga_tuple"."store", "openfga_tuple"."object_type", "openfga_tuple"."object_id", "openfga_tuple"."relation", "openfga_tuple"."_user", "openfga_tuple"."condition_name", "openfga_tuple"."condition_context", 0 FROM "openfga_tuple" WHERE "openfga_tuple"."id" = NEW."id";
END;

CREATE TRIGGER "tg_openfga_tuple_update" AFTER UPDATE ON "openfga_tuple" BEGIN
  SELECT RAISE(ABORT, 'A tuple never changes: delete it and write it again.') FROM "openfga_tuple" WHERE "openfga_tuple"."id" = NEW."id" AND (NOT 0);
END;

CREATE TRIGGER "tg_openfga_tuple_delete" AFTER DELETE ON "openfga_tuple" BEGIN
  INSERT INTO "openfga_changelog" ("store", "object_type", "object_id", "relation", "_user", "operation") SELECT OLD."store", OLD."object_type", OLD."object_id", OLD."relation", OLD."_user", 1;
END;
