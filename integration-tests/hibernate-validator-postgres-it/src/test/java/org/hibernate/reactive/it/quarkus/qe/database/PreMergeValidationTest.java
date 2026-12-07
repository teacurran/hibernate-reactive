/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright Red Hat Inc. and Hibernate Authors
 */
package org.hibernate.reactive.it.quarkus.qe.database;

import java.util.Collection;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.hibernate.cfg.Configuration;
import org.hibernate.cfg.ValidationSettings;
import org.hibernate.reactive.it.quarkus.qe.database.MergeValidationTest.Fruit;
import org.hibernate.reactive.it.quarkus.qe.database.MergeValidationTest.Tree;

import org.junit.jupiter.api.Test;

import io.vertx.junit5.Timeout;
import io.vertx.junit5.VertxTestContext;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.groups.Default;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hibernate.reactive.it.quarkus.qe.database.DatabaseHibernateReactiveTest.assertThrown;

/**
 * Hibernate ORM validates the groups of the "pre-merge" setting when an entity is merged,
 * including the entities reached by a cascade.
 * <p>
 * The merges run without a transaction, so that nothing is flushed:
 * the constraint violations can only come from the merge.
 *
 * @see MergeValidationTest
 */
@Timeout(value = 10, timeUnit = TimeUnit.MINUTES)
public class PreMergeValidationTest extends BaseReactiveIT {

	@Override
	protected Collection<Class<?>> annotatedEntities() {
		return List.of( Fruit.class, Tree.class );
	}

	@Override
	protected void setProperties(Configuration configuration) {
		super.setProperties( configuration );
		configuration.setProperty( ValidationSettings.JAKARTA_MERGE_VALIDATION_GROUP, Default.class.getName() );
	}

	@Test
	public void mergeValidEntity(VertxTestContext context) {
		final Fruit fruit = new Fruit( "Apple" );
		test( context, getMutinySessionFactory()
				.withTransaction( s -> s.persist( fruit ) )
				.invoke( () -> fruit.setName( "Banana" ) )
				.chain( () -> getMutinySessionFactory().withTransaction( s -> s.merge( fruit ) ) )
				.chain( () -> getMutinySessionFactory().withSession( s -> s.find( Fruit.class, fruit.getId() ) ) )
				.invoke( found -> assertThat( found ).isEqualTo( fruit ) )
		);
	}

	@Test
	public void mergeInvalidEntity(VertxTestContext context) {
		final Fruit fruit = new Fruit( "Apple" );
		test( context, getMutinySessionFactory()
				.withTransaction( s -> s.persist( fruit ) )
				.invoke( () -> fruit.setName( "A name that is too long" ) )
				.chain( () -> assertThrown( ConstraintViolationException.class, getMutinySessionFactory()
						.withSession( s -> s.merge( fruit ) ) ) )
				.invoke( e -> {
					assertThat( e ).hasMessageContaining( "during merge time" );
					assertThat( e.getConstraintViolations() )
							.extracting( violation -> (Object) violation.getRootBean() )
							.containsExactly( fruit );
				} )
		);
	}

	@Test
	public void mergeInvalidCascadedEntity(VertxTestContext context) {
		final Tree tree = new Tree( "Oak" );
		final Fruit fruit = new Fruit( "Apple", tree );
		test( context, getMutinySessionFactory()
				.withTransaction( s -> s.persist( fruit ) )
				.invoke( () -> tree.setName( "A name that is too long" ) )
				.chain( () -> assertThrown( ConstraintViolationException.class, getMutinySessionFactory()
						.withSession( s -> s.merge( fruit ) ) ) )
				.invoke( e -> {
					assertThat( e ).hasMessageContaining( "during merge time" );
					assertThat( e.getConstraintViolations() )
							.extracting( violation -> (Object) violation.getRootBean() )
							.containsExactly( tree );
				} )
		);
	}
}
