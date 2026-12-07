/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright Red Hat Inc. and Hibernate Authors
 */
package org.hibernate.reactive.it.quarkus.qe.database;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import io.vertx.junit5.Timeout;
import io.vertx.junit5.VertxTestContext;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.Size;

import static jakarta.persistence.CascadeType.MERGE;
import static jakarta.persistence.CascadeType.PERSIST;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hibernate.reactive.it.quarkus.qe.database.DatabaseHibernateReactiveTest.assertThrown;

/**
 * Hibernate ORM adds its Bean Validation listener to the listeners of the merge event.
 * By default, it doesn't validate any group when an entity is merged,
 * but merge must still work when the listener is there.
 *
 * @see PreMergeValidationTest
 */
@Timeout(value = 10, timeUnit = TimeUnit.MINUTES)
public class MergeValidationTest extends BaseReactiveIT {

	@Override
	protected Collection<Class<?>> annotatedEntities() {
		return List.of( Fruit.class, Tree.class );
	}

	@Test
	public void mergeDetachedEntity(VertxTestContext context) {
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
	public void mergeDoesNotValidateByDefault(VertxTestContext context) {
		// Without a transaction, nothing is flushed: only the merge could fail
		final Fruit fruit = new Fruit( "Apple" );
		test( context, getMutinySessionFactory()
				.withTransaction( s -> s.persist( fruit ) )
				.invoke( () -> fruit.setName( "A name that is too long" ) )
				.chain( () -> getMutinySessionFactory().withSession( s -> s.merge( fruit ) ) )
				.invoke( merged -> assertThat( merged ).isEqualTo( fruit ) )
		);
	}

	@Test
	public void updateIsValidatedAfterMerge(VertxTestContext context) {
		final Fruit fruit = new Fruit( "Apple" );
		test( context, getMutinySessionFactory()
				.withTransaction( s -> s.persist( fruit ) )
				.invoke( () -> fruit.setName( "A name that is too long" ) )
				.chain( () -> assertThrown( ConstraintViolationException.class, getMutinySessionFactory()
						.withTransaction( s -> s.merge( fruit ) ) ) )
				.invoke( e -> assertThat( e ).hasMessageContaining( "during update time" ) )
		);
	}

	@Entity(name = "Fruit")
	@Table(name = "MergeValidationFruit")
	public static class Fruit {

		@Id
		@GeneratedValue
		private Long id;

		@Size(max = 10)
		private String name;

		@ManyToOne(cascade = { PERSIST, MERGE })
		private Tree tree;

		public Fruit() {
		}

		public Fruit(String name) {
			this.name = name;
		}

		public Fruit(String name, Tree tree) {
			this.name = name;
			this.tree = tree;
		}

		public Long getId() {
			return id;
		}

		public String getName() {
			return name;
		}

		public void setName(String name) {
			this.name = name;
		}

		public Tree getTree() {
			return tree;
		}

		@Override
		public boolean equals(Object o) {
			if ( this == o ) {
				return true;
			}
			if ( o == null || getClass() != o.getClass() ) {
				return false;
			}
			Fruit fruit = (Fruit) o;
			return Objects.equals( name, fruit.name );
		}

		@Override
		public int hashCode() {
			return Objects.hashCode( name );
		}

		@Override
		public String toString() {
			return id + ":" + name;
		}
	}

	@Entity(name = "Tree")
	@Table(name = "MergeValidationTree")
	public static class Tree {

		@Id
		@GeneratedValue
		private Long id;

		@Size(max = 10)
		private String name;

		public Tree() {
		}

		public Tree(String name) {
			this.name = name;
		}

		public Long getId() {
			return id;
		}

		public String getName() {
			return name;
		}

		public void setName(String name) {
			this.name = name;
		}

		@Override
		public boolean equals(Object o) {
			if ( this == o ) {
				return true;
			}
			if ( o == null || getClass() != o.getClass() ) {
				return false;
			}
			Tree tree = (Tree) o;
			return Objects.equals( name, tree.name );
		}

		@Override
		public int hashCode() {
			return Objects.hashCode( name );
		}

		@Override
		public String toString() {
			return id + ":" + name;
		}
	}
}
